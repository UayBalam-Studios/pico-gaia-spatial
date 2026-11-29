package com.uaybalam.gaia.core.editor

import com.uaybalam.gaia.core.TestFixtures
import com.uaybalam.gaia.core.config.FenceConfig
import com.uaybalam.gaia.core.geom.Polygon
import com.uaybalam.gaia.core.geom.PolygonOps
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.plan.PlacedItem
import com.uaybalam.gaia.core.plan.PlanAction
import com.uaybalam.gaia.core.plan.PlanReducer
import com.uaybalam.gaia.core.plan.PlanTotals
import com.uaybalam.gaia.core.plan.Plot
import com.uaybalam.gaia.core.plan.PlotShape
import com.uaybalam.gaia.core.plan.Rejection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FenceEdgeTest {
    private val square = listOf(Vec2(-5.0, -5.0), Vec2(5.0, -5.0), Vec2(5.0, 5.0), Vec2(-5.0, 5.0))
    private val catalog = TestFixtures.fencingCatalog
    private val fence = catalog[FenceConfig.TYPE_ID]!!
    private val fenced = TestFixtures.plan().copy(plot = Plot(vertices = square, shape = PlotShape.RECT))

    @Test
    fun `the 10 m edge takes 6 panels stopping short of each corner`() {
        val panels = FenceEdge.layout(square, 0, fence.footprintW)
        val xs = listOf(-3.93, -2.358, -0.786, 0.786, 2.358, 3.93)
        assertEquals(6, panels.size)
        panels.forEachIndexed { k, panel ->
            assertEquals(xs[k], panel.x, EPS)
            assertEquals(if (k % 2 == 0) -4.88 else -4.876, panel.z, EPS)
            assertEquals(0.0, panel.yawDeg, EPS)
        }
    }

    @Test
    fun `every panel's footprint is inside the boundary`() {
        val polygon = Polygon(square)
        for (edge in square.indices) {
            for (panel in FenceEdge.layout(square, edge, fence.footprintW)) {
                val item = PlacedItem("i", fence.id, panel.x, panel.z, panel.yawDeg)
                assertTrue(PolygonOps.rectInside(polygon, item.footprint(fence)))
            }
        }
    }

    @Test
    fun `an edge of 1 m takes one panel at its middle`() {
        val narrow = listOf(Vec2(0.0, 0.0), Vec2(1.0, 0.0), Vec2(1.0, 5.0), Vec2(0.0, 5.0))
        val panel = FenceEdge.layout(narrow, 0, fence.footprintW).single()
        assertEquals(0.5, panel.x, EPS)
        assertEquals(0.12, panel.z, EPS)
    }

    @Test
    fun `a 14_62 m edge takes 8 panels`() {
        assertEquals(8, FenceEdge.panelCount(14.62, fence.footprintW))
    }

    @Test
    fun `fencing is one action that costs 6 panels`() {
        val result = PlanReducer.reduce(fenced, PlanAction.PlaceFenceEdge(0), TestFixtures.context(catalog = catalog))
        assertEquals(List(6) { FenceConfig.TYPE_ID }, result.plan.items.map { it.typeId })
        val event = result.events.single()
        assertEquals("fence_edge", event.name)
        assertEquals(0, event["edge"])
        assertEquals(6, event["panels"])
        assertEquals(10.0, event["length"])
        assertEquals(3600, PlanTotals.of(result.plan, catalog).total)
    }

    @Test
    fun `a plan that can't hold every panel places none`() {
        val full = fenced.copy(items = List(196) { PlacedItem("i_$it", "tomato", 0.0, 0.0, 0.0) })
        val result = PlanReducer.reduce(full, PlanAction.PlaceFenceEdge(0), TestFixtures.context(catalog = catalog))
        assertEquals(Rejection.MAX_ITEMS, result.rejection)
        assertEquals(196, result.plan.items.size)
    }

    @Test
    fun `there's no fencing without a boundary or past the last edge`() {
        val ctx = TestFixtures.context(catalog = catalog)
        assertEquals(Rejection.NO_BOUNDARY, PlanReducer.reduce(TestFixtures.plan(), PlanAction.PlaceFenceEdge(0), ctx).rejection)
        assertEquals(Rejection.NOT_FOUND, PlanReducer.reduce(fenced, PlanAction.PlaceFenceEdge(4), ctx).rejection)
    }

    @Test
    fun `a catalog without the panel fences nothing, whatever gates it has`() {
        val result = PlanReducer.reduce(fenced, PlanAction.PlaceFenceEdge(0), TestFixtures.context())
        assertEquals(Rejection.UNKNOWN_TYPE, result.rejection)
        assertEquals(emptyList<PlacedItem>(), result.plan.items)
    }

    private companion object {
        const val EPS = 1e-9
    }
}
