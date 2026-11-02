package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.TestFixtures
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.plan.PlacedItem
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.plan.PlanCodec
import com.uaybalam.gaia.core.plan.PlanRead
import com.uaybalam.gaia.core.plan.Plot
import com.uaybalam.gaia.core.rules.PlacementRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClearancesTest {
    private val catalog = TestFixtures.catalog
    private val square = Plot(vertices = listOf(Vec2(-5.0, -5.0), Vec2(5.0, -5.0), Vec2(5.0, 5.0), Vec2(-5.0, 5.0)))

    private fun item(n: Int, type: String, x: Double, z: Double, yaw: Double = 0.0) = PlacedItem("i_$n", type, x, z, yaw)

    private fun plan(vararg items: PlacedItem, plot: Plot = Plot()): Plan = TestFixtures.plan().copy(items = items.toList(), plot = plot)

    private fun lines(plan: Plan, uid: String) = Clearances.of(plan, catalog, PlacementRules.evaluate(plan, catalog), uid)

    @Test
    fun `a bed gets its neighbor and the nearest side, nearest first`() {
        val found = lines(plan(item(1, "bed", 0.0, 0.0), item(2, "coop", 3.0, 0.0), plot = square), "i_1")
        assertEquals(2, found.size)
        assertEquals(ClearanceTarget.Item("i_2"), found[0].target)
        assertEquals(1.40, found[0].distance, EPS)
        assertEquals(0.95, found[0].from.x, EPS)
        assertEquals(2.35, found[0].to.x, EPS)
        // x = 5 ties with x = −5, and edge B → C wins on its index.
        assertEquals(ClearanceTarget.Edge(1), found[1].target)
        assertEquals(4.05, found[1].distance, EPS)
        assertEquals(0.95, found[1].from.x, EPS)
        assertEquals(5.0, found[1].to.x, EPS)
    }

    @Test
    fun `an overlapping pair is at 0 and says so`() {
        val found = lines(plan(item(1, "bed", 0.0, 0.0), item(2, "coop", 1.5, 0.0)), "i_1").single()
        assertEquals(0.0, found.distance, EPS)
        assertTrue(found.overlaps)
    }

    @Test
    fun `a footprint across a side is at 0 from it`() {
        val found = lines(plan(item(1, "bed", 4.5, 0.0), plot = square), "i_1").single()
        assertEquals(ClearanceTarget.Edge(1), found.target)
        assertTrue(found.overlaps)
    }

    @Test
    fun `an item past 10 m is left out`() {
        assertTrue(lines(plan(item(1, "bed", 0.0, 0.0), item(2, "coop", 20.0, 0.0)), "i_1").isEmpty())
        assertFalse(lines(plan(item(1, "bed", 0.0, 0.0), item(2, "coop", 10.0, 0.0)), "i_1").isEmpty())
    }

    @Test
    fun `only the two nearest items count`() {
        val found =
            lines(plan(item(1, "bed", 0.0, 0.0), item(2, "coop", 3.0, 0.0), item(3, "coop", 6.0, 0.0), item(4, "coop", 9.0, 0.0)), "i_1")
        assertEquals(listOf<ClearanceTarget>(ClearanceTarget.Item("i_2"), ClearanceTarget.Item("i_3")), found.map { it.target })
    }

    @Test
    fun `a tie goes to the earlier-placed item`() {
        val found = lines(plan(item(1, "bed", 0.0, 0.0), item(3, "coop", -3.0, 0.0), item(2, "coop", 3.0, 0.0)), "i_1")
        assertEquals(ClearanceTarget.Item("i_3"), found[0].target)
    }

    @Test
    fun `a plant in the selected bed is left out, and the bed of a selected plant`() {
        val together = plan(item(1, "bed", 0.0, 0.0), item(2, "tomato", 0.5, 0.0), item(3, "coop", 3.0, 0.0))
        assertEquals(listOf<ClearanceTarget>(ClearanceTarget.Item("i_3")), lines(together, "i_1").map { it.target })
        assertEquals(listOf<ClearanceTarget>(ClearanceTarget.Item("i_3")), lines(together, "i_2").map { it.target })
    }

    @Test
    fun `plants in other beds are left out, because their beds stand for them`() {
        val beds = plan(item(1, "bed", 0.0, 0.0), item(2, "bed", 0.0, 2.0), item(3, "tomato", 0.0, 2.0))
        assertEquals(listOf<ClearanceTarget>(ClearanceTarget.Item("i_2")), lines(beds, "i_1").map { it.target })
    }

    @Test
    fun `nothing around means no lines`() {
        assertTrue(lines(plan(item(1, "bed", 0.0, 0.0)), "i_1").isEmpty())
        assertTrue(lines(plan(item(1, "bed", 0.0, 0.0)), "nope").isEmpty())
    }

    @Test
    fun `the mockup's first bed shows the mockup's three lines`() {
        val mockup = (PlanCodec.decode(javaClass.getResource("/plan/mockup_homestead.json")!!.readText()) as PlanRead.Ok).plan
        val found = lines(mockup, "i_m01")
        assertEquals(ClearanceTarget.Item("i_m04"), found[0].target)
        assertEquals(0.70, found[0].distance, ROUGH)
        assertEquals(ClearanceTarget.Item("i_m08"), found[1].target)
        assertEquals(1.10, found[1].distance, ROUGH)
        assertEquals(ClearanceTarget.Edge(0), found[2].target)
        assertEquals(4.85, found[2].distance, ROUGH)
    }

    private companion object {
        const val EPS = 1e-9
        const val ROUGH = 0.005
    }
}
