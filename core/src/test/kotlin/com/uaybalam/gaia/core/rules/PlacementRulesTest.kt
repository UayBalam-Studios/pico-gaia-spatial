package com.uaybalam.gaia.core.rules

import com.uaybalam.gaia.core.TestFixtures
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.plan.PlacedItem
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.plan.PlanCodec
import com.uaybalam.gaia.core.plan.PlanRead
import com.uaybalam.gaia.core.plan.Plot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlacementRulesTest {
    private val catalog = TestFixtures.catalog
    private val square = Plot(vertices = listOf(Vec2(-5.0, -5.0), Vec2(5.0, -5.0), Vec2(5.0, 5.0), Vec2(-5.0, 5.0)))

    private fun item(n: Int, type: String, x: Double, z: Double, yaw: Double = 0.0) = PlacedItem("i_$n", type, x, z, yaw)

    private fun plan(vararg items: PlacedItem, plot: Plot = Plot()): Plan = TestFixtures.plan().copy(items = items.toList(), plot = plot)

    private fun rules(plan: Plan) = PlacementRules.evaluate(plan, catalog)

    @Test
    fun `a tomato in a bed sits on its soil with no warning`() {
        val bed = item(1, "bed", 0.0, 0.0)
        val tomato = item(2, "tomato", 0.5, 0.0)
        val result = rules(plan(bed, tomato))
        assertEquals(ItemStatus.InContainer("i_1"), result.status("i_2"))
        assertEquals(ItemStatus.Ok, result.status("i_1"))
        assertEquals(0, result.warnings)
        assertEquals(0.30, result.baseM(tomato), EPS)
        assertEquals(0.0, result.baseM(bed), EPS)
    }

    @Test
    fun `a plant's height offset adds to the soil's`() {
        val tomato = item(2, "tomato", 0.5, 0.0).copy(dy = 0.04)
        assertEquals(0.34, rules(plan(item(1, "bed", 0.0, 0.0), tomato)).baseM(tomato), EPS)
    }

    @Test
    fun `a greenhouse floor is lower than a bed's soil`() {
        val tomato = item(2, "tomato", 0.0, 0.0)
        assertEquals(0.10, rules(plan(item(1, "greenhouse", 0.0, 0.0), tomato)).baseM(tomato), EPS)
    }

    @Test
    fun `a plant needs its center inside the inner rectangle`() {
        // The bed is 1.90 wide with a 0.08 inset, so its inner rectangle ends at x = 0.87.
        val inside = rules(plan(item(1, "bed", 0.0, 0.0), item(2, "tomato", 0.86, 0.0)))
        assertEquals(ItemStatus.InContainer("i_1"), inside.status("i_2"))
        val past = rules(plan(item(1, "bed", 0.0, 0.0), item(2, "tomato", 0.90, 0.0)))
        assertEquals(ItemStatus.Overlap("i_1"), past.status("i_2"))
    }

    @Test
    fun `the earlier container wins and the other still warns`() {
        val tomato = item(3, "tomato", 0.0, 0.0)
        val result = rules(plan(item(1, "bed", 0.0, 0.0), item(2, "bed", 0.1, 0.0), tomato))
        assertEquals(ItemStatus.Overlap("i_2"), result.status("i_3"))
        assertEquals("i_1", result.containers["i_3"])
        assertEquals(0.30, result.baseM(tomato), EPS)
    }

    @Test
    fun `crowded plants are too close, both ways`() {
        val result = rules(plan(item(1, "tomato", 2.0, 2.0), item(2, "tomato", 2.5, 2.0)))
        assertEquals(ItemStatus.TooClose("i_2"), result.status("i_1"))
        assertEquals(ItemStatus.TooClose("i_1"), result.status("i_2"))
        assertEquals(2, result.warnings)
    }

    @Test
    fun `structures that touch overlap`() {
        val result = rules(plan(item(1, "bed", 0.0, 0.0), item(2, "coop", 1.5, 0.0)))
        assertEquals(ItemStatus.Overlap("i_2"), result.status("i_1"))
        assertEquals(ItemStatus.Overlap("i_1"), result.status("i_2"))
    }

    @Test
    fun `fence panels and path stones never warn against their own kind`() {
        val fences = rules(plan(item(1, "fence", 0.0, 3.0), item(2, "fence", 1.85, 3.0)))
        assertEquals(ItemStatus.Ok, fences.status("i_1"))
        assertEquals(ItemStatus.Ok, fences.status("i_2"))
        val stones = rules(plan(item(1, "path", 0.0, 0.0), item(2, "path", 0.5, 0.0)))
        assertEquals(0, stones.warnings)
    }

    @Test
    fun `without a boundary nothing is outside`() {
        assertEquals(0, rules(plan(item(1, "bed", 400.0, 0.0))).outside)
    }

    @Test
    fun `across the boundary is outside, above its overlaps`() {
        val result = rules(plan(item(1, "bed", 4.5, 0.0), item(2, "coop", 3.0, 0.0), plot = square))
        assertEquals(ItemStatus.Outside, result.status("i_1"))
        assertEquals(ItemStatus.Overlap("i_1"), result.status("i_2"))
        assertEquals(1, result.outside)
        assertEquals(2, result.warnings)
    }

    @Test
    fun `a sliver under 1 cm isn't an overlap`() {
        val result = rules(plan(item(1, "compost", 0.0, 0.0), item(2, "compost", 0.895, 0.0)))
        assertEquals(0, result.warnings)
    }

    @Test
    fun `an unknown type is left out`() {
        val result = rules(plan(item(1, "unicorn", 0.0, 0.0), item(2, "bed", 0.0, 0.0)))
        assertEquals(ItemStatus.Ok, result.status("i_2"))
        assertEquals(1, result.statuses.size)
    }

    @Test
    fun `the mockup plan has no warnings and its plants are in their beds`() {
        val mockup = (PlanCodec.decode(javaClass.getResource("/plan/mockup_homestead.json")!!.readText()) as PlanRead.Ok).plan
        val result = rules(mockup)
        assertEquals(0, result.warnings)
        assertEquals(0, result.outside)
        assertEquals("i_m01", result.containers["i_m02"])
        assertEquals("i_m04", result.containers["i_m05"])
        assertEquals("i_m08", result.containers["i_m09"])
        assertEquals(6, result.statuses.values.count { it is ItemStatus.InContainer })
    }

    @Test
    fun `200 items evaluate quickly, even all on one spot`() {
        val types = listOf("bed", "tomato", "coop", "fence", "path")
        val spread = plan(*Array(200) { item(it, types[it % types.size], (it % 20) * 2.0, (it / 20) * 2.0) }, plot = square)
        val piled = plan(*Array(200) { item(it, types[it % types.size], 0.0, 0.0) }, plot = square)
        for (each in listOf(spread, piled)) {
            val fastest = (1..BEST_OF).minOf { val start = System.nanoTime(); rules(each); (System.nanoTime() - start) / NANOS_PER_MS }
            assertTrue("took $fastest ms", fastest < 50)
        }
    }

    private companion object {
        const val EPS = 1e-9
        const val BEST_OF = 3
        const val NANOS_PER_MS = 1_000_000L
    }
}
