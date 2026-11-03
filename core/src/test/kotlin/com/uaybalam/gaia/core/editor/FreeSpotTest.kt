package com.uaybalam.gaia.core.editor

import com.uaybalam.gaia.core.TestFixtures
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.plan.PlacedItem
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.plan.Plot
import com.uaybalam.gaia.core.plan.PlotShape
import com.uaybalam.gaia.core.plan.SiteFrame
import kotlin.math.abs
import kotlin.math.round
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** FR-40's "+" reference: beds on a 10 × 10 boundary with a 0.25 m grid. */
class FreeSpotTest {
    private val bed = TestFixtures.catalog["bed"]!!
    private val square =
        TestFixtures.plan().copy(plot = Plot(listOf(Vec2(-5.0, -5.0), Vec2(5.0, -5.0), Vec2(5.0, 5.0), Vec2(-5.0, 5.0)), PlotShape.RECT))

    private fun place(plan: Plan, times: Int): List<Vec2> {
        var current = plan
        val spots = ArrayList<Vec2>()
        repeat(times) {
            val spot = FreeSpot.find(current, TestFixtures.catalog, bed, 0.0, Vec2.ZERO, 0.25)!!
            spots += spot
            current = current.copy(items = current.items + PlacedItem("i_$it", "bed", spot.x, spot.z, 0.0))
        }
        return spots
    }

    private fun assertSpot(expected: Vec2, actual: Vec2) {
        assertEquals(expected.x, actual.x, 1e-9)
        assertEquals(expected.z, actual.z, 1e-9)
    }

    @Test
    fun `beds land at the center, then below it, then above it`() {
        val spots = place(square, 3)
        assertSpot(Vec2(0.0, 0.0), spots[0])
        assertSpot(Vec2(0.0, -1.25), spots[1])
        assertSpot(Vec2(0.0, 1.25), spots[2])
    }

    @Test
    fun `without a boundary the second bed lands in the same place`() {
        val spots = place(TestFixtures.plan(), 2)
        assertSpot(Vec2(0.0, -1.25), spots[1])
    }

    @Test
    fun `a full area finds nothing`() {
        val small = TestFixtures.plan().copy(plot = Plot(listOf(Vec2(-1.0, -0.6), Vec2(1.0, -0.6), Vec2(1.0, 0.6), Vec2(-1.0, 0.6)), PlotShape.RECT))
        val full = small.copy(items = listOf(PlacedItem("i_a", "bed", 0.0, 0.0, 0.0)))
        assertNull(FreeSpot.find(full, TestFixtures.catalog, bed, 0.0, Vec2.ZERO, 0.25))
    }

    @Test
    fun `candidates lie on the site frame's grid`() {
        val plan = TestFixtures.mockupPlan
        val psi0 = SiteFrame.psi0(plan.plot)
        val c0 = Snap.point(Vec2(8.0, 8.0), SnapSettings(true, 0.25), psi0)
        val spot = FreeSpot.find(plan, TestFixtures.catalog, bed, psi0, c0, 0.25)!!
        val offset = SiteFrame.toSite(spot, psi0) - SiteFrame.toSite(c0, psi0)
        assertTrue(abs(offset.x / 0.25 - round(offset.x / 0.25)) < 1e-9)
        assertTrue(abs(offset.z / 0.25 - round(offset.z / 0.25)) < 1e-9)
    }
}
