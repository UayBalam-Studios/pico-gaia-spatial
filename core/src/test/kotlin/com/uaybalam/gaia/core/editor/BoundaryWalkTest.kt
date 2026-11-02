package com.uaybalam.gaia.core.editor

import com.uaybalam.gaia.core.TestFixtures
import com.uaybalam.gaia.core.geom.Polygon
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.plan.PlanAction
import com.uaybalam.gaia.core.plan.PlanReducer
import com.uaybalam.gaia.core.plan.PlotShape
import com.uaybalam.gaia.core.plan.PlotSource
import org.junit.Assert.assertEquals
import org.junit.Test

class BoundaryWalkTest {
    private val corners = listOf(Vec2(0.0, 0.0), Vec2(10.0, 0.0), Vec2(10.0, 8.0), Vec2(0.0, 8.0))

    @Test
    fun `the walked corners become a positive polygon`() {
        val result = PlanReducer.reduce(TestFixtures.plan(), PlanAction.SetBoundary(corners), TestFixtures.context())
        val polygon = Polygon(result.plan.plot.vertices)
        assertEquals(80.0, polygon.signedArea(), EPS)
        assertEquals(36.0, polygon.perimeter(), EPS)
        assertEquals(PlotShape.POLYGON, result.plan.plot.shape)
        assertEquals(PlotSource.WALKED, result.plan.plot.source)
        val finished = result.events.first()
        assertEquals("boundary_walk_finished", finished.name)
        assertEquals(4, finished["vertices"])
        assertEquals(80.0, finished["area"])
        assertEquals(36.0, finished["perimeter"])
        assertEquals("plot_changed", result.events[1].name)
    }

    @Test
    fun `the same corners listed in reverse make the same polygon`() {
        val ctx = TestFixtures.context()
        val forward = PlanReducer.reduce(TestFixtures.plan(), PlanAction.SetBoundary(corners), ctx).plan.plot
        val backward = PlanReducer.reduce(TestFixtures.plan(), PlanAction.SetBoundary(corners.reversed()), ctx).plan.plot
        assertEquals(forward.vertices, backward.vertices)
    }

    @Test
    fun `a corner rounds to 1 cm`() {
        assertEquals(WalkStep.Added(Vec2(1.23, 4.57)), BoundaryWalk.add(emptyList(), Vec2(1.234, 4.566)))
    }

    @Test
    fun `a corner back at the first finishes the walk without being added`() {
        assertEquals(WalkStep.Closes, BoundaryWalk.add(corners, Vec2(0.3, 0.2)))
    }

    @Test
    fun `the first corner can't close a walk of two`() {
        assertEquals(WalkStep.Added(Vec2(0.3, 0.2)), BoundaryWalk.add(corners.take(2), Vec2(0.3, 0.2)))
    }

    @Test
    fun `a corner right next to the last one is ignored`() {
        assertEquals(WalkStep.Ignored(BoundaryWalk.TOO_CLOSE), BoundaryWalk.add(corners.take(2), Vec2(10.15, 0.0)))
    }

    @Test
    fun `a 65th corner is ignored`() {
        val full = List(64) { Vec2(it.toDouble(), 0.0) }
        assertEquals(WalkStep.Ignored(BoundaryWalk.TOO_MANY), BoundaryWalk.add(full, Vec2(100.0, 50.0)))
    }

    private companion object {
        const val EPS = 1e-9
    }
}
