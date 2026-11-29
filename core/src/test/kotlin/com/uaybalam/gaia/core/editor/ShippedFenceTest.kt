package com.uaybalam.gaia.core.editor

import com.uaybalam.gaia.core.TestFixtures
import com.uaybalam.gaia.core.catalog.Kind
import com.uaybalam.gaia.core.config.FenceConfig
import com.uaybalam.gaia.core.geom.Polygon
import com.uaybalam.gaia.core.geom.PolygonOps
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.plan.PlacedItem
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.plan.PlanAction
import com.uaybalam.gaia.core.plan.PlanReducer
import com.uaybalam.gaia.core.plan.Plot
import com.uaybalam.gaia.core.plan.PlotShape
import com.uaybalam.gaia.core.rules.PlacementRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Fence this edge with the catalog the app ships: panels, and no gates (FR-19). */
class ShippedFenceTest {
    private val catalog = TestFixtures.liveCatalog
    private val panel = catalog[FenceConfig.TYPE_ID]!!
    private val gate = catalog["fence"]!!
    private val square = listOf(Vec2(-5.0, -5.0), Vec2(5.0, -5.0), Vec2(5.0, 5.0), Vec2(-5.0, 5.0))
    private val fenced = TestFixtures.plan().copy(plot = Plot(vertices = square, shape = PlotShape.RECT))

    private fun fence(plan: Plan, vararg edges: Int): Plan {
        val ctx = TestFixtures.context(catalog = catalog)
        return edges.fold(plan) { at, edge -> PlanReducer.reduce(at, PlanAction.PlaceFenceEdge(edge), ctx).plan }
    }

    @Test
    fun `the panel and the gate are two fence items`() {
        assertEquals("Fence Panel", panel.name)
        assertEquals("Fence Gate", gate.name)
        assertEquals(Kind.FENCE, panel.kind)
        assertEquals(Kind.FENCE, gate.kind)
    }

    @Test
    fun `an edge is lined with panels, as many as the button says`() {
        val items = fence(fenced, 0).items
        assertEquals(setOf("fencepanel"), items.map { it.typeId }.toSet())
        assertEquals(FenceEdge.panelCount(10.0, panel.footprintW), items.size)
        assertEquals(6, items.size)
        assertNotEquals(FenceEdge.panelCount(10.0, gate.footprintW), items.size)
    }

    @Test
    fun `every panel keeps inside the boundary, with neighbors that meet`() {
        val polygon = Polygon(square)
        val items = fence(fenced, 0).items
        items.forEach { assertTrue(PolygonOps.rectInside(polygon, it.footprint(panel))) }
        items.zipWithNext { a, b -> assertTrue(a.position.distanceTo(b.position) <= panel.footprintW) }
    }

    @Test
    fun `a whole boundary fenced, corners and all, warns about nothing`() {
        val result = PlacementRules.evaluate(fence(fenced, 0, 1, 2, 3), catalog)
        assertEquals(24, result.statuses.size)
        assertEquals(0, result.warnings)
    }

    @Test
    fun `a gate from an earlier plan stays in its plan and doesn't warn against the panels`() {
        val old = PlacedItem("i_gate", "fence", 0.0, -4.88, 0.0)
        val plan = fence(fenced.copy(items = listOf(old)), 0)
        assertEquals(old, plan.items.first())
        assertEquals(7, plan.items.size)
        assertEquals(0, PlacementRules.evaluate(plan, catalog).warnings)
    }

    @Test
    fun `duplicating a panel goes end to end`() {
        val source = PlacedItem("i_1", panel.id, 0.1, 0.2, 90.0)
        val copy = Duplicator.position(source, listOf(source), catalog, SnapSettings(true, 0.25))
        assertEquals(0.1, copy.x, EPS)
        assertEquals(0.2 + panel.footprintW, copy.z, EPS)
    }

    private companion object {
        const val EPS = 1e-9
    }
}
