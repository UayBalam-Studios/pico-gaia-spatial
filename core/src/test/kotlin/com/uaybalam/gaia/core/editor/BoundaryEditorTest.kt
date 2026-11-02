package com.uaybalam.gaia.core.editor

import com.uaybalam.gaia.core.TestFixtures
import com.uaybalam.gaia.core.config.PlotConfig
import com.uaybalam.gaia.core.geom.Polygon
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.geom.edgeLength
import com.uaybalam.gaia.core.plan.NorthSource
import com.uaybalam.gaia.core.plan.PlanAction
import com.uaybalam.gaia.core.plan.PlanReducer
import com.uaybalam.gaia.core.plan.Plot
import com.uaybalam.gaia.core.plan.PlotEvents
import com.uaybalam.gaia.core.plan.PlotShape
import com.uaybalam.gaia.core.plan.PlotSource
import com.uaybalam.gaia.core.plan.Rejection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BoundaryEditorTest {
    private val square =
        Plot(
            vertices = listOf(Vec2(-5.0, -5.0), Vec2(5.0, -5.0), Vec2(5.0, 5.0), Vec2(-5.0, 5.0)),
            shape = PlotShape.RECT,
            source = PlotSource.TYPED,
        )

    private fun done(edit: BoundaryEdit): Plot = (edit as BoundaryEdit.Done).plot

    private fun refusal(edit: BoundaryEdit): Rejection = (edit as BoundaryEdit.Refused).rejection

    @Test
    fun `typing one side moves only its end vertex`() {
        val plot = done(BoundaryEditor.setEdgeLength(square, 1, 12.0))
        assertEquals(5.0, plot.vertices[2].x, EPS)
        assertEquals(7.0, plot.vertices[2].z, EPS)
        val polygon = Polygon(plot.vertices)
        assertEquals(110.0, polygon.area(), EPS)
        assertEquals(42.20, polygon.perimeter(), 0.005)
        assertEquals(10.198, plot.vertices.edgeLength(2), 0.001)
    }

    @Test
    fun `the last edge moves vertex 0`() {
        val plot = done(BoundaryEditor.setEdgeLength(square, 3, 12.0))
        assertEquals(-5.0, plot.vertices[0].x, EPS)
        assertEquals(-7.0, plot.vertices[0].z, EPS)
    }

    @Test
    fun `a transform moves every vertex and keeps shape, source and orientation`() {
        val plot = done(BoundaryEditor.transform(square, 90.0, 1.0, 2.0))
        val expected = listOf(Vec2(6.0, -3.0), Vec2(6.0, 7.0), Vec2(-4.0, 7.0), Vec2(-4.0, -3.0))
        plot.vertices.forEachIndexed { i, v ->
            assertEquals(expected[i].x, v.x, EPS)
            assertEquals(expected[i].z, v.z, EPS)
        }
        assertEquals(100.0, Polygon(plot.vertices).signedArea(), EPS)
        assertEquals(PlotShape.RECT, plot.shape)
        assertEquals(PlotSource.TYPED, plot.source)
    }

    @Test
    fun `a transform turns an imported north, and only that`() {
        val imported = square.copy(northBearingDeg = 0.0, northSource = NorthSource.IMPORTED)
        val edit = BoundaryEditor.transform(imported, 90.0, 1.0, 2.0) as BoundaryEdit.Done
        assertEquals(270.0, edit.plot.northBearingDeg!!, EPS)
        assertEquals("north_set", PlotEvents.changed(imported, edit.plot).last().name)
        val faced = square.copy(northBearingDeg = 40.0, northSource = NorthSource.FACED)
        assertEquals(40.0, done(BoundaryEditor.transform(faced, 90.0, 1.0, 2.0)).northBearingDeg!!, EPS)
    }

    @Test
    fun `a corner inserts at the edge's midpoint after its start`() {
        val plot = done(BoundaryEditor.insertVertex(square, 0))
        assertEquals(5, plot.vertices.size)
        assertEquals(Vec2(0.0, -5.0), plot.vertices[1])
        assertEquals(PlotShape.POLYGON, plot.shape)
        assertEquals(PlotSource.EDITED, plot.source)
    }

    @Test
    fun `three corners can't lose another`() {
        val triangle = Plot(vertices = listOf(Vec2(0.0, 0.0), Vec2(5.0, 0.0), Vec2(0.0, 5.0)))
        assertEquals(Rejection.BOUNDARY_TOO_FEW, refusal(BoundaryEditor.deleteVertex(triangle, 0)))
        assertEquals(3, done(BoundaryEditor.deleteVertex(square, 0)).vertices.size)
    }

    @Test
    fun `a move that crosses the boundary is refused`() {
        assertEquals(Rejection.BOUNDARY_SELF_INTERSECTS, refusal(BoundaryEditor.moveVertex(square, 0, 8.0, 0.0, 0.01)))
    }

    @Test
    fun `a move that leaves under 1 m2 is refused`() {
        val small = Plot(vertices = listOf(Vec2(0.0, 0.0), Vec2(1.0, 0.0), Vec2(1.0, 1.5), Vec2(0.0, 1.5)))
        assertEquals(Rejection.BOUNDARY_TOO_SMALL, refusal(BoundaryEditor.moveVertex(small, 2, 0.5, 0.5, 0.01)))
    }

    @Test
    fun `typed moves snap to 10 cm and garden moves to 1 cm`() {
        assertEquals(6.1, done(BoundaryEditor.moveVertex(square, 2, 6.13, 5.0, PlotConfig.BOUNDARY_SNAP_M)).vertices[2].x, EPS)
        assertEquals(6.13, done(BoundaryEditor.moveVertex(square, 2, 6.134, 5.0, PlotConfig.GARDEN_SNAP_M)).vertices[2].x, EPS)
    }

    @Test
    fun `edits make the shape a polygon and the source edited`() {
        for (edit in listOf(BoundaryEditor.moveVertex(square, 2, 6.0, 5.0, 0.01), BoundaryEditor.setEdgeLength(square, 0, 9.0))) {
            assertEquals(PlotShape.POLYGON, done(edit).shape)
            assertEquals(PlotSource.EDITED, done(edit).source)
        }
    }

    @Test
    fun `without a boundary edge and vertex actions are refused`() {
        val none = Plot()
        assertEquals(Rejection.NO_BOUNDARY, refusal(BoundaryEditor.moveVertex(none, 0, 1.0, 1.0, 0.01)))
        assertEquals(Rejection.NO_BOUNDARY, refusal(BoundaryEditor.insertVertex(none, 0)))
        assertEquals(Rejection.NO_BOUNDARY, refusal(BoundaryEditor.deleteVertex(none, 0)))
        assertEquals(Rejection.NO_BOUNDARY, refusal(BoundaryEditor.setEdgeLength(none, 0, 5.0)))
        assertEquals(Rejection.NO_BOUNDARY, refusal(BoundaryEditor.transform(none, 0.0, 0.0, 0.0)))
    }

    @Test
    fun `a rectangle centers on the origin, or on the boundary it replaces`() {
        val first = done(BoundaryEditor.setRect(Plot(), 15.0, 10.0))
        assertEquals(listOf(Vec2(-7.5, -5.0), Vec2(7.5, -5.0), Vec2(7.5, 5.0), Vec2(-7.5, 5.0)), first.vertices)
        assertEquals(PlotShape.RECT, first.shape)
        assertEquals(PlotSource.TYPED, first.source)
        val moved = Plot(vertices = listOf(Vec2(0.0, 0.0), Vec2(10.0, 0.0), Vec2(10.0, 8.0), Vec2(0.0, 8.0)))
        val next = done(BoundaryEditor.setRect(moved, 12.0, 8.0))
        assertEquals(Vec2(-1.0, 0.0), next.vertices[0])
        assertEquals(Vec2(11.0, 8.0), next.vertices[2])
    }

    @Test
    fun `a rectangle's sides round to 2 decimals and stay in range`() {
        assertEquals(14.62, done(BoundaryEditor.setRect(Plot(), 14.6189, 10.0)).vertices[1].x * 2, EPS)
        assertEquals(Rejection.BOUNDARY_TOO_SMALL, refusal(BoundaryEditor.setRect(Plot(), 0.5, 10.0)))
        assertEquals(Rejection.BOUNDARY_TOO_LARGE, refusal(BoundaryEditor.setRect(Plot(), 1000.5, 10.0)))
    }

    @Test
    fun `side lengths stay in range`() {
        assertEquals(Rejection.BOUNDARY_TOO_SMALL, refusal(BoundaryEditor.setEdgeLength(square, 0, 0.05)))
        assertEquals(Rejection.BOUNDARY_TOO_LARGE, refusal(BoundaryEditor.setEdgeLength(square, 0, 1000.5)))
    }

    @Test
    fun `a boundary needs 3 to 64 corners inside 1 km`() {
        assertEquals(Rejection.BOUNDARY_TOO_FEW, BoundaryEditor.problemWith(listOf(Vec2.ZERO, Vec2(5.0, 0.0))))
        val many = List(65) { Vec2(100 * kotlin.math.cos(it * 0.0966), 100 * kotlin.math.sin(it * 0.0966)) }
        assertEquals(Rejection.BOUNDARY_TOO_MANY, BoundaryEditor.problemWith(many))
        val wide = listOf(Vec2(-600.0, 0.0), Vec2(600.0, 0.0), Vec2(600.0, 10.0), Vec2(-600.0, 10.0))
        assertEquals(Rejection.BOUNDARY_TOO_LARGE, BoundaryEditor.problemWith(wide))
        val thin = listOf(Vec2(0.0, 0.0), Vec2(50.0, 0.0), Vec2(50.0, 0.5), Vec2(0.0, 0.5))
        assertEquals(Rejection.BOUNDARY_TOO_SMALL, BoundaryEditor.problemWith(thin))
        val far = listOf(Vec2(1001.0, 0.0), Vec2(1005.0, 0.0), Vec2(1005.0, 5.0), Vec2(1001.0, 5.0))
        assertEquals(Rejection.OUT_OF_RANGE, BoundaryEditor.problemWith(far))
    }

    @Test
    fun `the reducer logs each accepted edit and each refusal`() {
        val ctx = TestFixtures.context()
        val plan = TestFixtures.plan()
        val made = PlanReducer.reduce(plan, PlanAction.SetRect(15.0, 10.0), ctx)
        val changed = made.events.first { it.name == "plot_changed" }
        assertEquals(PlotShape.RECT, changed["shape"])
        assertEquals(4, changed["vertices"])
        assertEquals(150.0, changed["area"])
        assertEquals(50.0, changed["perimeter"])
        assertEquals(PlotSource.TYPED, changed["source"])
        val bad = PlanReducer.reduce(made.plan, PlanAction.MoveVertex(0, 8.0, 0.0, 0.01), ctx)
        assertEquals(Rejection.BOUNDARY_SELF_INTERSECTS, bad.rejection)
        assertTrue(bad.plan === made.plan)
        val rejected = bad.events.single()
        assertEquals("plot_edit_rejected", rejected.name)
        assertEquals("move_vertex", rejected["op"])
        assertEquals(Rejection.BOUNDARY_SELF_INTERSECTS, rejected["reason"])
    }

    @Test
    fun `clearing leaves no boundary and is undoable as one action`() {
        val ctx = TestFixtures.context()
        val made = PlanReducer.reduce(TestFixtures.plan(), PlanAction.SetRect(15.0, 10.0), ctx).plan
        val cleared = PlanReducer.reduce(made, PlanAction.ClearBoundary, ctx)
        assertEquals(Plot(), cleared.plan.plot)
        assertEquals(0, cleared.events.first { it.name == "plot_changed" }["vertices"])
        assertEquals("clear_boundary", PlanAction.ClearBoundary.undoName)
    }

    private companion object {
        const val EPS = 1e-9
    }
}
