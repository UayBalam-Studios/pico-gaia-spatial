package com.uaybalam.gaia.core.sheet

import com.uaybalam.gaia.core.catalog.Catalog
import com.uaybalam.gaia.core.config.ExportConfig
import com.uaybalam.gaia.core.config.MapConfig
import com.uaybalam.gaia.core.garden.AlignMath
import com.uaybalam.gaia.core.geom.Bounds
import com.uaybalam.gaia.core.geom.Polygon
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.geom.edgeEnd
import com.uaybalam.gaia.core.map.MapLayout
import com.uaybalam.gaia.core.map.MapTransform
import com.uaybalam.gaia.core.map.ScaleBar
import com.uaybalam.gaia.core.money.MoneyFormat
import com.uaybalam.gaia.core.plan.North
import com.uaybalam.gaia.core.plan.PinKind
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.plan.PlanTotals
import com.uaybalam.gaia.core.plan.PlotSource
import com.uaybalam.gaia.core.plan.SiteFrame
import com.uaybalam.gaia.core.units.Units
import kotlin.math.atan2

/** What a sheet shape is painted with: ink, muted text, the boundary's brown, the markers' cyan, a swatch or a pin's color. */
sealed interface SheetPaint {
    data object Ink : SheetPaint

    data object Muted : SheetPaint

    data object Boundary : SheetPaint

    data object Marker : SheetPaint

    data class Swatch(val hex: String, val alpha: Double) : SheetPaint

    data class Pin(val kind: PinKind) : SheetPaint
}

enum class SheetAlign { START, CENTER, END }

/** One shape on the sheet, in px with y down. */
sealed interface SheetShape {
    /** Text whose top is at [y], or whose baseline is when [baseline]. */
    class Text(
        val text: String,
        val x: Double,
        val y: Double,
        val size: Double,
        val bold: Boolean,
        val align: SheetAlign,
        val paint: SheetPaint,
        val baseline: Boolean = false,
    ) : SheetShape

    class Polygon(val points: List<Vec2>, val fill: SheetPaint?, val stroke: SheetPaint?, val strokeWidth: Double) : SheetShape

    class Dot(val at: Vec2, val diameter: Double, val paint: SheetPaint) : SheetShape

    class Flag(val at: Vec2, val size: Double, val letter: String) : SheetShape

    /** The north arrow, pointing [angleDeg] clockwise from up, and north's letter. */
    class NorthArrow(val at: Vec2, val size: Double, val angleDeg: Double, val letter: String) : SheetShape

    class Line(val a: Vec2, val b: Vec2, val width: Double, val paint: SheetPaint) : SheetShape
}

/** The sheet's words, from strings.xml: the subtitle's parts, the no-boundary line, the total, the footer and north's letter. */
class SheetTexts(
    val noBoundary: String,
    val source: (PlotSource) -> String,
    val date: String,
    val total: String,
    val estimate: (String) -> String,
    val footer: String,
    val north: String = "N",
)

/** A laid-out sheet: [drawing] is the drawing area every plan shape stays inside. */
class PlanSheet(val sizePx: Int, val drawing: Bounds, val shapes: List<SheetShape>)

/** FR-36's PNG plan sheet as primitives, pure. It never shows coordinates (PRIV-02). */
object PlanSheetLayout {
    fun layout(plan: Plan, catalog: Catalog, texts: SheetTexts): PlanSheet {
        val shapes = ArrayList<SheetShape>()
        val m = ExportConfig.MARGIN_PX
        val size = ExportConfig.SHEET_PX.toDouble()
        shapes += SheetShape.Text(plan.name, m, ExportConfig.TITLE_TOP_PX, ExportConfig.TITLE_SIZE_PX, true, SheetAlign.START, SheetPaint.Ink)
        shapes += SheetShape.Text(subtitle(plan, texts), m, ExportConfig.SUBTITLE_TOP_PX, ExportConfig.SUBTITLE_SIZE_PX, false, SheetAlign.START, SheetPaint.Muted)
        val drawing = Bounds(m, ExportConfig.DRAWING_TOP_PX, m + ExportConfig.DRAWING_W_PX, ExportConfig.DRAWING_TOP_PX + ExportConfig.DRAWING_H_PX)
        val t = transform(plan, catalog, drawing)
        shapes += drawingShapes(plan, catalog, t)
        shapes += scaleBar(plan, t, drawing)
        northAngle(plan, t)?.let {
            val at = Vec2(drawing.maxX - ExportConfig.NORTH_ARROW_PX, drawing.minZ + ExportConfig.NORTH_ARROW_PX)
            shapes += SheetShape.NorthArrow(at, ExportConfig.NORTH_ARROW_PX, it, texts.north)
        }
        shapes += legend(plan, catalog, texts)
        shapes += SheetShape.Text(texts.footer, size / 2, ExportConfig.FOOTER_BASELINE_PX, ExportConfig.FOOTER_SIZE_PX, false, SheetAlign.CENTER, SheetPaint.Muted, baseline = true)
        return PlanSheet(ExportConfig.SHEET_PX, drawing, shapes)
    }

    /** "339.60 m² · 15.65 × 21.70 m · Walked · Oct 24, 2026", in the site frame (FR-42), or "No boundary yet". */
    fun subtitle(plan: Plan, texts: SheetTexts): String {
        if (!plan.plot.hasBoundary) return texts.noBoundary
        val size = SiteFrame.size(plan.plot)
        val dims = "${Units.lengthBare(size.width, plan.units)} × ${Units.length(size.depth, plan.units)}"
        return listOf(Units.area(Polygon(plan.plot.vertices).area(), plan.units), dims, texts.source(plan.plot.source), texts.date).joinToString(JOIN)
    }

    /** FR-32's PLAN fit into the drawing area, turned to the site frame. */
    fun transform(plan: Plan, catalog: Catalog, drawing: Bounds): MapTransform {
        val phi = MapLayout.planPhi(plan, northUp = false)
        val box = MapLayout.rotatedBounds(plan, catalog, phi)
        val scale = MapLayout.fitScale(box, drawing.width, drawing.depth, MapConfig.PAD_DP)
        val center = AlignMath.rotate(-phi, Vec2((box.minX + box.maxX) / 2, (box.minZ + box.maxZ) / 2))
        return MapTransform((drawing.minX + drawing.maxX) / 2, (drawing.minZ + drawing.maxZ) / 2, scale, phi, center)
    }

    private fun drawingShapes(plan: Plan, catalog: Catalog, t: MapTransform): List<SheetShape> {
        val shapes = ArrayList<SheetShape>()
        val ring = plan.plot.vertices
        if (plan.plot.hasBoundary) {
            shapes += SheetShape.Polygon(ring.map(t::toCanvas), null, SheetPaint.Boundary, ExportConfig.BOUNDARY_STROKE_PX)
            val centroid = t.toCanvas(Polygon(ring).centroid())
            for (i in ring.indices) {
                val a = ring[i]
                val b = ring.edgeEnd(i)
                val mid = t.toCanvas((a + b) * HALF)
                // Nudged away from the middle so the text sits outside the line.
                val away = (mid - centroid).let { if (it.length() == 0.0) it else it * (ExportConfig.EDGE_LABEL_OUT_PX / it.length()) }
                shapes += SheetShape.Text(Units.length(a.distanceTo(b), plan.units), mid.x + away.x, mid.z + away.z, ExportConfig.EDGE_LABEL_PX, false, SheetAlign.CENTER, SheetPaint.Muted)
            }
        }
        plan.items.forEachIndexed { index, item ->
            val type = catalog[item.typeId] ?: return@forEachIndexed
            val corners = item.footprint(type).corners().map(t::toCanvas)
            shapes += SheetShape.Polygon(corners, SheetPaint.Swatch(type.swatch, ExportConfig.SWATCH_ALPHA), SheetPaint.Ink, ExportConfig.ITEM_STROKE_PX)
            val at = t.toCanvas(item.position)
            shapes += SheetShape.Text("${index + 1}", at.x, at.z - ExportConfig.ITEM_NUMBER_PX / 2, ExportConfig.ITEM_NUMBER_PX, true, SheetAlign.CENTER, SheetPaint.Ink)
        }
        for (pin in plan.pins) {
            val at = t.toCanvas(pin.position)
            shapes += SheetShape.Dot(at, ExportConfig.PIN_DOT_PX, SheetPaint.Pin(pin.kind))
            shapes += SheetShape.Text(pin.label, at.x, at.z + ExportConfig.PIN_DOT_PX, ExportConfig.PIN_LABEL_PX, false, SheetAlign.CENTER, SheetPaint.Ink)
        }
        for (marker in plan.site.markers) {
            val at = t.toCanvas(Vec2(marker.x, marker.z))
            shapes += SheetShape.Flag(at, ExportConfig.MARKER_FLAG_PX, marker.id.name)
            shapes +=
                SheetShape.Text(
                    "${marker.id.name}$JOIN${marker.label}",
                    at.x,
                    at.z + ExportConfig.LABEL_GAP_PX,
                    ExportConfig.PIN_LABEL_PX,
                    false,
                    SheetAlign.CENTER,
                    SheetPaint.Ink,
                )
        }
        return shapes
    }

    /** FR-32's ScaleBar at most 400 px long, at the drawing area's bottom left. */
    private fun scaleBar(plan: Plan, t: MapTransform, drawing: Bounds): List<SheetShape> {
        val bar = ScaleBar.pick(t.scale, plan.units, ExportConfig.SCALE_BAR_MAX_PX)
        val y = drawing.maxZ - ExportConfig.LABEL_GAP_PX
        val a = Vec2(drawing.minX + ExportConfig.LABEL_GAP_PX, y)
        val b = Vec2(a.x + bar.length, y)
        return listOf(
            SheetShape.Line(a, b, ExportConfig.BOUNDARY_STROKE_PX, SheetPaint.Ink),
            SheetShape.Text(bar.text, a.x, y - ExportConfig.SCALE_BAR_TEXT_PX - ExportConfig.LABEL_GAP_PX, ExportConfig.SCALE_BAR_TEXT_PX, false, SheetAlign.START, SheetPaint.Ink),
        )
    }

    /** Where plan north points on the sheet, clockwise from up; null when north isn't known. */
    private fun northAngle(plan: Plan, t: MapTransform): Double? {
        val deg = plan.plot.northBearingDeg ?: return null
        val n = AlignMath.rotate(t.phiDeg, North.direction(deg))
        return Math.toDegrees(atan2(n.x, -n.z))
    }

    /** Types in catalog order, two columns of ten, then the total. */
    private fun legend(plan: Plan, catalog: Catalog, texts: SheetTexts): List<SheetShape> {
        val shapes = ArrayList<SheetShape>()
        val totals = PlanTotals.of(plan, catalog)
        val columnWidth = ExportConfig.DRAWING_W_PX / ExportConfig.LEGEND_COLUMNS
        val numbers = plan.items.withIndex().groupBy({ it.value.typeId }, { it.index + 1 })
        totals.rows.take(ExportConfig.LEGEND_ROWS_PER_COLUMN * ExportConfig.LEGEND_COLUMNS).forEachIndexed { i, row ->
            val column = i / ExportConfig.LEGEND_ROWS_PER_COLUMN
            val x = ExportConfig.MARGIN_PX + column * columnWidth
            val y = ExportConfig.LEGEND_TOP_PX + (i % ExportConfig.LEGEND_ROWS_PER_COLUMN) * ExportConfig.LEGEND_ROW_PX
            val s = ExportConfig.LEGEND_SWATCH_PX
            shapes +=
                SheetShape.Polygon(
                    listOf(Vec2(x, y), Vec2(x + s, y), Vec2(x + s, y + s), Vec2(x, y + s)),
                    SheetPaint.Swatch(row.type.swatch, 1.0),
                    SheetPaint.Ink,
                    1.0,
                )
            val label = "${ranges(numbers[row.type.id].orEmpty())}  ${row.type.name} × ${row.count}"
            shapes += SheetShape.Text(label, x + s + ExportConfig.LABEL_GAP_PX, y, ExportConfig.LEGEND_TEXT_PX, false, SheetAlign.START, SheetPaint.Ink)
            shapes +=
                SheetShape.Text(
                    texts.estimate(MoneyFormat.format(row.subtotal, plan.region)),
                    x + columnWidth - ExportConfig.LEGEND_PRICE_INSET_PX,
                    y,
                    ExportConfig.LEGEND_TEXT_PX,
                    false,
                    SheetAlign.END,
                    SheetPaint.Muted,
                )
        }
        val right = ExportConfig.SHEET_PX - ExportConfig.MARGIN_PX
        shapes += SheetShape.Text(texts.total, ExportConfig.MARGIN_PX, ExportConfig.TOTAL_TOP_PX, ExportConfig.TOTAL_SIZE_PX, true, SheetAlign.START, SheetPaint.Ink)
        shapes +=
            SheetShape.Text(
                texts.estimate(MoneyFormat.format(totals.total, plan.region)),
                right,
                ExportConfig.TOTAL_TOP_PX,
                ExportConfig.TOTAL_SIZE_PX,
                true,
                SheetAlign.END,
                SheetPaint.Ink,
            )
        return shapes
    }

    /** Placement numbers as ranges: 1, 2, 3, 7 → "1–3, 7". */
    fun ranges(numbers: List<Int>): String {
        if (numbers.isEmpty()) return ""
        val parts = ArrayList<String>()
        var start = numbers[0]
        var end = start
        for (n in numbers.drop(1)) {
            if (n == end + 1) {
                end = n
            } else {
                parts += if (start == end) "$start" else "$start–$end"
                start = n
                end = n
            }
        }
        parts += if (start == end) "$start" else "$start–$end"
        return parts.joinToString(", ")
    }

    private const val HALF = 0.5
    private const val JOIN = " · "
}
