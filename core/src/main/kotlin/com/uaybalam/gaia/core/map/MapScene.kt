package com.uaybalam.gaia.core.map

import com.uaybalam.gaia.core.catalog.Catalog
import com.uaybalam.gaia.core.config.MapConfig
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.geom.edgeEnd
import com.uaybalam.gaia.core.plan.PinKind
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.rules.ItemStatus
import com.uaybalam.gaia.core.rules.RulesResult
import com.uaybalam.gaia.core.units.Units

/** What a map shape is painted with (UI-11b): a fixed role, an item's swatch at [alpha], or a pin kind's color. */
sealed interface MapPaint {
    data class Role(val role: MapRole) : MapPaint

    data class Swatch(val hex: String, val alpha: Double) : MapPaint

    data class PinColor(val kind: PinKind) : MapPaint
}

enum class MapRole { BOUNDARY_FILL, BOUNDARY_EDGE, ITEM_EDGE, SELECTED, OUTSIDE, CAUTION, MEASURE, CANDIDATE, MARKER }

/** One shape on the map, in canvas units (dp), y down. */
sealed interface MapShape {
    class Polygon(val points: List<Vec2>, val fill: MapPaint?, val stroke: MapPaint?, val strokeWidth: Double) : MapShape

    class Line(val a: Vec2, val b: Vec2, val paint: MapPaint, val width: Double) : MapShape

    class Dot(val at: Vec2, val diameter: Double, val paint: MapPaint) : MapShape

    /** A marker's flag with its letter. */
    class Flag(val at: Vec2, val size: Double, val letter: String) : MapShape

    /** A text label centered just above [at]. */
    class Label(val at: Vec2, val text: String) : MapShape
}

/** PlannerWindow's 2D plan map (UI-11b) as shapes, in drawing order; the composable only paints them. */
class MapScene(val transform: MapTransform, val shapes: List<MapShape>)

/** What the map is drawn from. [candidate] is the import preview's boundary in plan meters, or null. */
class MapSceneInput(
    val plan: Plan,
    val catalog: Catalog?,
    val rules: RulesResult,
    val selectedUid: String?,
    val candidate: List<Vec2>?,
    val transform: MapTransform,
)

/** UI-11b's scene, pure: boundary, footprints, warnings, the selection, measurements, pins, markers and the candidate. */
object MapSceneBuilder {
    fun build(input: MapSceneInput): MapScene {
        val plan = input.plan
        val t = input.transform
        val shapes = ArrayList<MapShape>()
        if (plan.plot.hasBoundary) {
            shapes +=
                MapShape.Polygon(
                    plan.plot.vertices.map(t::toCanvas),
                    MapPaint.Role(MapRole.BOUNDARY_FILL),
                    MapPaint.Role(MapRole.BOUNDARY_EDGE),
                    MapConfig.BOUNDARY_STROKE_DP,
                )
        }
        for (item in plan.items) {
            val type = input.catalog?.get(item.typeId) ?: continue
            val corners = item.footprint(type).corners().map(t::toCanvas)
            shapes += MapShape.Polygon(corners, MapPaint.Swatch(type.swatch, MapConfig.SWATCH_ALPHA), MapPaint.Role(MapRole.ITEM_EDGE), MapConfig.ITEM_STROKE_DP)
            val warning =
                when (input.rules.status(item.uid)) {
                    ItemStatus.Outside -> MapRole.OUTSIDE
                    is ItemStatus.Overlap, is ItemStatus.TooClose -> MapRole.CAUTION
                    else -> null
                }
            if (warning != null) shapes += MapShape.Polygon(corners, null, MapPaint.Role(warning), MapConfig.WARNING_STROKE_DP)
        }
        val selected = input.selectedUid?.let(plan::item)
        val selectedType = selected?.let { input.catalog?.get(it.typeId) }
        if (selected != null && selectedType != null) {
            shapes +=
                MapShape.Polygon(
                    selected.footprint(selectedType).corners().map(t::toCanvas),
                    null,
                    MapPaint.Role(MapRole.SELECTED),
                    MapConfig.SELECTED_STROKE_DP,
                )
        }
        for (measurement in plan.measurements) {
            val a = t.toCanvas(measurement.a)
            val b = t.toCanvas(measurement.b)
            shapes += MapShape.Line(a, b, MapPaint.Role(MapRole.MEASURE), MapConfig.MEASURE_STROKE_DP)
            shapes += MapShape.Label((a + b) * HALF, Units.length(measurement.length, plan.units))
        }
        for (pin in plan.pins) {
            val at = t.toCanvas(pin.position)
            shapes += MapShape.Dot(at, MapConfig.PIN_DOT_DP, MapPaint.PinColor(pin.kind))
            shapes += MapShape.Label(at, pin.label)
        }
        for (marker in plan.site.markers) {
            shapes += MapShape.Flag(t.toCanvas(Vec2(marker.x, marker.z)), MapConfig.MARKER_FLAG_DP, marker.id.name)
        }
        input.candidate?.let { ring ->
            shapes += MapShape.Polygon(ring.map(t::toCanvas), null, MapPaint.Role(MapRole.CANDIDATE), MapConfig.CANDIDATE_STROKE_DP)
        }
        return MapScene(t, shapes)
    }

    /** Side lengths at each edge's midpoint, for the PNG sheet (FR-36). */
    fun edgeLabels(plan: Plan, t: MapTransform): List<MapShape.Label> =
        plan.plot.vertices.indices.map { i ->
            val a = plan.plot.vertices[i]
            val b = plan.plot.vertices.edgeEnd(i)
            MapShape.Label(t.toCanvas((a + b) * HALF), Units.length(a.distanceTo(b), plan.units))
        }

    private const val HALF = 0.5
}
