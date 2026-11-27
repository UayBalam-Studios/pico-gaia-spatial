package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.TestFixtures
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.plan.PlanAction
import com.uaybalam.gaia.core.plan.PlanReducer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GardenBoundsTest {
    private val ctx = TestFixtures.context()

    private fun assertPoints(expected: List<Vec2>, actual: List<Vec2>) {
        assertEquals(expected.size, actual.size)
        for (i in expected.indices) {
            assertEquals(expected[i].x, actual[i].x, EPS)
            assertEquals(expected[i].z, actual[i].z, EPS)
        }
    }

    @Test
    fun `without a boundary the markers span a square with A and B in the middle of opposite sides`() {
        val plan = PlanReducer.reduce(TestFixtures.plan(), PlanAction.SetMarkers(Vec2.ZERO, "Post", Vec2(6.0, 0.0), "Gate"), ctx).plan
        val bounds = GardenBoundsRule.of(plan)!!
        assertEquals(BoundsSource.MARKERS, bounds.source)
        assertPoints(listOf(Vec2(0.0, -3.0), Vec2(6.0, -3.0), Vec2(6.0, 3.0), Vec2(0.0, 3.0)), bounds.polygon)
    }

    @Test
    fun `the square turns with the line between the markers`() {
        val bounds = GardenBoundsRule.fromMarkers(Vec2(1.0, 1.0), Vec2(1.0, 5.0))!!
        assertPoints(listOf(Vec2(3.0, 1.0), Vec2(3.0, 5.0), Vec2(-1.0, 5.0), Vec2(-1.0, 1.0)), bounds.polygon)
    }

    @Test
    fun `a boundary is the bounds, markers or not`() {
        var plan = PlanReducer.reduce(TestFixtures.plan(), PlanAction.SetRect(12.0, 8.0), ctx).plan
        plan = PlanReducer.reduce(plan, PlanAction.SetMarkers(Vec2.ZERO, "Post", Vec2(6.0, 0.0), "Gate"), ctx).plan
        val bounds = GardenBoundsRule.of(plan)!!
        assertEquals(BoundsSource.BOUNDARY, bounds.source)
        assertEquals(plan.plot.vertices, bounds.polygon)
    }

    @Test
    fun `no boundary and no markers means no bounds`() {
        assertNull(GardenBoundsRule.of(TestFixtures.plan()))
        assertNull(GardenBoundsRule.fromMarkers(Vec2(2.0, 2.0), Vec2(2.0, 2.0)))
    }

    private companion object {
        const val EPS = 1e-9
    }
}
