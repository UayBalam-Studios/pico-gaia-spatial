package com.uaybalam.gaia.core.sheet

import com.uaybalam.gaia.core.TestFixtures
import com.uaybalam.gaia.core.geo.GeoPoint
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.garden.MarkerId
import com.uaybalam.gaia.core.plan.Pin
import com.uaybalam.gaia.core.plan.PinKind
import com.uaybalam.gaia.core.plan.PlacedItem
import com.uaybalam.gaia.core.plan.Plot
import com.uaybalam.gaia.core.plan.PlotShape
import com.uaybalam.gaia.core.plan.PlotSource
import com.uaybalam.gaia.core.plan.Site
import com.uaybalam.gaia.core.plan.SiteMarker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** FR-36's PNG sheet as primitives. */
class PlanSheetLayoutTest {
    private val texts =
        SheetTexts(
            noBoundary = "No boundary yet",
            source = { it.name.lowercase().replaceFirstChar(Char::uppercase) },
            date = "Nov 2, 2026",
            total = "Total",
            estimate = { "Est. $it" },
            footer = "Made with Gaia · Prices are estimates",
        )

    private val plan =
        TestFixtures.plan().copy(
            plot =
                Plot(
                    listOf(Vec2(0.0, 0.0), Vec2(12.0, 0.0), Vec2(12.0, 8.0), Vec2(0.0, 8.0)),
                    PlotShape.POLYGON,
                    PlotSource.WALKED,
                    northBearingDeg = 30.0,
                    location = GeoPoint(20.123456, -100.654321),
                ),
            site = Site(listOf(SiteMarker(MarkerId.A, 0.0, 0.0, "Gate"), SiteMarker(MarkerId.B, 12.0, 0.0, "Shed"))),
            items =
                listOf(
                    PlacedItem("i_1", "bed", 3.0, 3.0, 0.0),
                    PlacedItem("i_2", "tomato", 6.0, 4.0, 0.0),
                    PlacedItem("i_3", "bed", 9.0, 3.0, 0.0),
                ),
            pins = listOf(Pin("n_1", PinKind.WATER, "Tap", 1.0, 7.0), Pin("n_2", PinKind.TREE, "Oak", 11.0, 7.0)),
        )

    private val sheet = PlanSheetLayout.layout(plan, TestFixtures.catalog, texts)
    private val texts_ = sheet.shapes.filterIsInstance<SheetShape.Text>()

    @Test
    fun `the title, subtitle and footer sit where FR-36 says`() {
        assertEquals(2048, sheet.sizePx)
        val title = texts_.first { it.text == plan.name }
        assertEquals(96.0, title.y, 0.0)
        assertEquals(64.0, title.size, 0.0)
        val subtitle = texts_.first { it.y == 184.0 }
        assertEquals("96 m² · 12.00 × 8.00 m · Walked · Nov 2, 2026", subtitle.text)
        val footer = texts_.first { it.baseline }
        assertEquals(1952.0, footer.y, 0.0)
    }

    @Test
    fun `the drawing fits its area`() {
        assertEquals(248.0, sheet.drawing.minZ, 0.0)
        assertEquals(1448.0, sheet.drawing.maxZ, 0.0)
        assertEquals(1856.0, sheet.drawing.width, 0.0)
        val points =
            sheet.shapes.flatMap {
                when (it) {
                    is SheetShape.Polygon -> if (it.points.size == 4 && it.points[0].z >= 1480.0) emptyList() else it.points
                    is SheetShape.Dot -> listOf(it.at)
                    is SheetShape.Flag -> listOf(it.at)
                    else -> emptyList()
                }
            }
        assertTrue(points.all { it.x in 96.0..1952.0 && it.z in 248.0..1448.0 })
    }

    @Test
    fun `numbered footprints, pins, markers and a legend row per type`() {
        listOf("1", "2", "3").forEach { n -> assertTrue(texts_.any { it.text == n && it.bold }) }
        assertEquals(2, sheet.shapes.count { it is SheetShape.Dot })
        assertTrue(texts_.any { it.text == "Tap" } && texts_.any { it.text == "Oak" })
        assertEquals(listOf("A", "B"), sheet.shapes.filterIsInstance<SheetShape.Flag>().map { it.letter })
        val legend = texts_.filter { it.y >= 1480.0 && it.y < 1856.0 && it.align == SheetAlign.START }
        assertEquals(2, legend.size)
        assertTrue(legend.any { it.text.startsWith("1, 3  ") })
        assertTrue(sheet.shapes.any { it is SheetShape.NorthArrow })
    }

    @Test
    fun `no coordinates anywhere, and a scale bar under 400 px`() {
        assertFalse(texts_.any { it.text.contains("20.12") || it.text.contains("100.65") })
        val bar = sheet.shapes.filterIsInstance<SheetShape.Line>().single()
        assertTrue(bar.b.x - bar.a.x <= 400.0)
    }

    @Test
    fun `without a boundary the subtitle says so`() {
        val bare = PlanSheetLayout.layout(plan.copy(plot = Plot()), TestFixtures.catalog, texts)
        assertTrue(bare.shapes.filterIsInstance<SheetShape.Text>().any { it.text == "No boundary yet" && it.y == 184.0 })
    }

    @Test
    fun `placement numbers fold into ranges`() {
        assertEquals("1–3, 7", PlanSheetLayout.ranges(listOf(1, 2, 3, 7)))
        assertEquals("4", PlanSheetLayout.ranges(listOf(4)))
    }
}
