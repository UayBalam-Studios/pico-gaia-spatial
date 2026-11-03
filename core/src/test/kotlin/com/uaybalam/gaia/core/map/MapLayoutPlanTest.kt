package com.uaybalam.gaia.core.map

import com.uaybalam.gaia.core.TestFixtures
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.geom.edgeEnd
import com.uaybalam.gaia.core.plan.MapView
import com.uaybalam.gaia.core.plan.NorthSource
import com.uaybalam.gaia.core.plan.Pin
import com.uaybalam.gaia.core.plan.PinKind
import com.uaybalam.gaia.core.plan.PlacedItem
import com.uaybalam.gaia.core.plan.Plot
import com.uaybalam.gaia.core.plan.PlotShape
import com.uaybalam.gaia.core.plan.North
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** FR-32's PLAN mode, for the 2D map (UI-11b). */
class MapLayoutPlanTest {
    private val rect =
        TestFixtures.plan().copy(
            plot = Plot(listOf(Vec2(-10.0, -5.0), Vec2(10.0, -5.0), Vec2(10.0, 5.0), Vec2(-10.0, 5.0)), PlotShape.RECT),
        )

    @Test
    fun `a 20 x 10 m box fits at 34 dp per meter`() {
        val t = MapLayout.plan(rect, TestFixtures.catalog, 728.0, 584.0, MapView())
        assertEquals(34.0, t.scale, 1e-9)
        assertEquals(Vec2(364.0, 292.0), t.toCanvas(Vec2.ZERO))
    }

    @Test
    fun `the mockup plan's edges come out square to the map`() {
        val plan = TestFixtures.mockupPlan
        val t = MapLayout.plan(plan, TestFixtures.catalog, 728.0, 584.0, MapView())
        assertEquals(29.66, t.phiDeg, 0.01)
        val ring = plan.plot.vertices.map(t::toCanvas)
        for (i in ring.indices) {
            val d = ring.edgeEnd(i) - ring[i]
            assertTrue(kotlin.math.min(kotlin.math.abs(d.x), kotlin.math.abs(d.z)) < 0.01 * d.length())
        }
    }

    @Test
    fun `each zoom level doubles the scale`() {
        val fit = MapLayout.plan(rect, TestFixtures.catalog, 728.0, 584.0, MapView()).scale
        val zoomed = MapLayout.plan(rect, TestFixtures.catalog, 728.0, 584.0, MapView(zoomLevel = 2, centerX = 1.0))
        assertEquals(fit * 4, zoomed.scale, 1e-9)
    }

    @Test
    fun `a pan stays inside the box`() {
        val t = MapLayout.plan(rect, TestFixtures.catalog, 728.0, 584.0, MapView(zoomLevel = 1, centerX = 500.0, centerZ = -300.0))
        assertEquals(Vec2(10.0, -5.0), t.center)
    }

    @Test
    fun `north up with N 90 puts plan north at the top`() {
        val plan = rect.copy(plot = rect.plot.copy(northBearingDeg = 90.0, northSource = NorthSource.TYPED))
        val t = MapLayout.plan(plan, TestFixtures.catalog, 728.0, 584.0, MapView(northUp = true))
        val north = North.direction(90.0)
        assertEquals(Vec2(-1.0, 0.0).x, north.x, 1e-12)
        val up = t.toCanvas(north) - t.toCanvas(Vec2.ZERO)
        assertEquals(0.0, up.x, 1e-9)
        assertTrue(up.z < 0)
    }

    @Test
    fun `the hit test takes the footprint, then the nearest within 16 dp, then ground`() {
        val plan =
            rect.copy(
                items = listOf(PlacedItem("i_bed", "bed", 0.0, 0.0, 0.0)),
                pins = listOf(Pin("n_tap", PinKind.WATER, "Tap", 5.0, 0.0)),
            )
        val t = MapLayout.plan(plan, TestFixtures.catalog, 728.0, 584.0, MapView())
        assertEquals(MapTarget.Item("i_bed"), MapLayout.hit(t, plan, TestFixtures.catalog, t.toCanvas(Vec2(0.5, 0.2))).second)
        assertEquals(MapTarget.Item("i_bed"), MapLayout.hit(t, plan, TestFixtures.catalog, t.toCanvas(Vec2(1.2, 0.0))).second)
        assertEquals(MapTarget.Pin("n_tap"), MapLayout.hit(t, plan, TestFixtures.catalog, t.toCanvas(Vec2(5.3, 0.0))).second)
        assertEquals(MapTarget.Ground, MapLayout.hit(t, plan, TestFixtures.catalog, t.toCanvas(Vec2(3.0, 3.0))).second)
        val (point, _) = MapLayout.hit(t, plan, TestFixtures.catalog, t.toCanvas(Vec2(3.0, 3.0)))
        assertEquals(3.0, point.x, 1e-9)
        assertEquals(3.0, point.z, 1e-9)
    }

    @Test
    fun `an empty plan fits a 20 m square on the origin`() {
        val t = MapLayout.plan(TestFixtures.plan(), TestFixtures.catalog, 728.0, 584.0, MapView())
        assertEquals((584.0 - 48) / 20, t.scale, 1e-9)
        assertEquals(Vec2.ZERO, t.center)
    }
}
