package com.uaybalam.gaia.core.plan

import com.uaybalam.gaia.core.catalog.Catalog
import com.uaybalam.gaia.core.config.AlignConfig
import com.uaybalam.gaia.core.config.FenceConfig
import com.uaybalam.gaia.core.config.GardenConfig
import com.uaybalam.gaia.core.config.PlacementConfig
import com.uaybalam.gaia.core.config.PlotConfig
import com.uaybalam.gaia.core.editor.BoundaryEdit
import com.uaybalam.gaia.core.editor.BoundaryEditor
import com.uaybalam.gaia.core.editor.Duplicator
import com.uaybalam.gaia.core.editor.FenceEdge
import com.uaybalam.gaia.core.editor.Snap
import com.uaybalam.gaia.core.garden.MarkerId
import com.uaybalam.gaia.core.geo.GeoPoint
import com.uaybalam.gaia.core.geom.Angles
import com.uaybalam.gaia.core.geom.Polygon
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.geom.edgeLength
import com.uaybalam.gaia.core.ids.Clock
import com.uaybalam.gaia.core.ids.IdGen
import com.uaybalam.gaia.core.log.Evt
import kotlin.math.abs
import kotlin.math.round
import kotlin.math.roundToLong

/** What a reducer needs besides the plan (FR-03). */
class ReducerContext(val catalog: Catalog, val ids: IdGen, val clock: Clock)

/**
 * The plan's only writer (FR-03): pure, with time and ids passed in. A rejected action returns the plan unchanged.
 * `updatedAtMs` changes on content actions, `SetMarkers`, `SetMarkerLabel` and `Rename`.
 */
object PlanReducer {
    fun reduce(plan: Plan, action: PlanAction, ctx: ReducerContext): PlanResult =
        when (action) {
            is PlanAction.PlaceItem -> place(plan, action, ctx)
            is PlanAction.MoveItem -> move(plan, action, ctx)
            is PlanAction.RotateItem -> setYaw(plan, action.uid, ctx) { it.yawDeg + action.deltaDeg }
            is PlanAction.SetItemYaw -> setYaw(plan, action.uid, ctx) { action.yawDeg }
            is PlanAction.RaiseItem -> raise(plan, action, ctx)
            is PlanAction.DeleteItem -> delete(plan, action, ctx)
            is PlanAction.DuplicateItem -> duplicate(plan, action, ctx)
            PlanAction.ClearItems -> clear(plan, ctx)
            is PlanAction.PlaceFenceEdge -> placeFenceEdge(plan, action, ctx)
            is PlanAction.SetRect -> boundary(plan, action, ctx) { BoundaryEditor.setRect(it, action.w, action.d, action.source) }
            is PlanAction.SetBoundary -> boundary(plan, action, ctx) { BoundaryEditor.setBoundary(it, action.vertices) }
            is PlanAction.MoveVertex -> boundary(plan, action, ctx) { BoundaryEditor.moveVertex(it, action.i, action.x, action.z, action.snapM) }
            is PlanAction.InsertVertex -> boundary(plan, action, ctx) { BoundaryEditor.insertVertex(it, action.edge) }
            is PlanAction.DeleteVertex -> boundary(plan, action, ctx) { BoundaryEditor.deleteVertex(it, action.i) }
            is PlanAction.SetEdgeLength -> boundary(plan, action, ctx) { BoundaryEditor.setEdgeLength(it, action.edge, action.length) }
            is PlanAction.TransformBoundary -> boundary(plan, action, ctx) { BoundaryEditor.transform(it, action.psiDeg, action.tx, action.tz) }
            PlanAction.ClearBoundary -> clearBoundary(plan, ctx)
            is PlanAction.ReplaceBoundary -> boundary(plan, action, ctx) { BoundaryEditor.replace(it, action.vertices, action.info, rounded(action.location)) }
            is PlanAction.SetLocation -> setLocation(plan, action, ctx)
            is PlanAction.SetNorth -> setNorth(plan, action, ctx)
            is PlanAction.AddMeasurement -> addMeasurement(plan, action, ctx)
            PlanAction.ClearMeasurements -> clearMeasurements(plan, ctx)
            is PlanAction.AddPin -> addPin(plan, action, ctx)
            is PlanAction.RenamePin -> renamePin(plan, action, ctx)
            is PlanAction.DeletePin -> deletePin(plan, action, ctx)
            is PlanAction.RestoreContent -> PlanResult(plan.withContent(action.content).touched(ctx), PlotEvents.changed(plan.plot, action.content.plot))
            is PlanAction.SetMarkers -> setMarkers(plan, action, ctx)
            is PlanAction.SetMarkerLabel -> setMarkerLabel(plan, action, ctx)
            is PlanAction.SetMarkerAnchors -> setMarkerAnchors(plan, action)
            is PlanAction.TouchAligned -> PlanResult(plan.copy(site = plan.site.copy(lastAlignedAtMs = action.atMs)))
            is PlanAction.Rename -> rename(plan, action, ctx)
            is PlanAction.SetUnits -> PlanResult(plan.copy(units = action.units))
            is PlanAction.SetRegion -> PlanResult(plan.copy(region = action.region))
            is PlanAction.SetSun -> PlanResult(plan.copy(sun = action.sun))
            is PlanAction.SetMap -> PlanResult(plan.copy(map = action.map))
        }

    private fun place(plan: Plan, action: PlanAction.PlaceItem, ctx: ReducerContext): PlanResult {
        fun blocked(rejection: Rejection, reason: String) =
            PlanResult(plan, listOf(Evt("placement_blocked", "type" to action.typeId, "reason" to reason)), rejection)

        if (ctx.catalog[action.typeId] == null) return blocked(Rejection.UNKNOWN_TYPE, "unknown")
        if (plan.items.size >= PlacementConfig.MAX_ITEMS) return blocked(Rejection.MAX_ITEMS, "max_items")
        if (outOfRange(action.x, action.z)) return blocked(Rejection.OUT_OF_RANGE, "range")
        val item = PlacedItem(ctx.ids.itemUid(), action.typeId, action.x, action.z, Angles.normalize(action.yawDeg))
        val event =
            Evt(
                "item_placed",
                "uid" to item.uid,
                "type" to item.typeId,
                "x" to item.x,
                "z" to item.z,
                "yaw" to item.yawDeg,
                "source" to action.source.evt,
                "dist" to action.distM,
            )
        return PlanResult(plan.copy(items = plan.items + item).touched(ctx), listOf(event), newUid = item.uid)
    }

    private fun move(plan: Plan, action: PlanAction.MoveItem, ctx: ReducerContext): PlanResult {
        val item = plan.item(action.uid) ?: return PlanResult(plan, rejection = Rejection.NOT_FOUND)
        if (outOfRange(action.x, action.z)) return PlanResult(plan, rejection = Rejection.OUT_OF_RANGE)
        val event = Evt("item_moved", "uid" to item.uid, "x" to action.x, "z" to action.z, "how" to action.how.evt)
        return PlanResult(plan.replacing(item.copy(x = action.x, z = action.z)).touched(ctx), listOf(event))
    }

    private fun setYaw(plan: Plan, uid: String, ctx: ReducerContext, yaw: (PlacedItem) -> Double): PlanResult {
        val item = plan.item(uid) ?: return PlanResult(plan, rejection = Rejection.NOT_FOUND)
        val turned = item.copy(yawDeg = Angles.normalize(yaw(item)))
        return PlanResult(plan.replacing(turned).touched(ctx), listOf(Evt("item_rotated", "uid" to uid, "yaw" to turned.yawDeg)))
    }

    /** `dy` stays a whole multiple of its step, and limits compare at a tolerance, so 25 steps reach exactly 0.50 (FR-08). */
    private fun raise(plan: Plan, action: PlanAction.RaiseItem, ctx: ReducerContext): PlanResult {
        val item = plan.item(action.uid) ?: return PlanResult(plan, rejection = Rejection.NOT_FOUND)
        val step = GardenConfig.DY_STEP_M
        val dy = ((item.dy + action.deltaM) / step).roundToLong() * step
        if (abs(dy) > GardenConfig.DY_MAX_M + TOLERANCE) return PlanResult(plan, rejection = Rejection.DY_RANGE)
        val event = Evt("item_raised", "uid" to item.uid, "dy" to dy)
        return PlanResult(plan.replacing(item.copy(dy = dy)).touched(ctx), listOf(event))
    }

    private fun delete(plan: Plan, action: PlanAction.DeleteItem, ctx: ReducerContext): PlanResult {
        val item = plan.item(action.uid) ?: return PlanResult(plan, rejection = Rejection.NOT_FOUND)
        val event = Evt("item_deleted", "uid" to item.uid, "type" to item.typeId)
        return PlanResult(plan.copy(items = plan.items - item).touched(ctx), listOf(event))
    }

    private fun duplicate(plan: Plan, action: PlanAction.DuplicateItem, ctx: ReducerContext): PlanResult {
        val source = plan.item(action.uid) ?: return PlanResult(plan, rejection = Rejection.NOT_FOUND)
        fun blocked(rejection: Rejection, reason: String) =
            PlanResult(plan, listOf(Evt("duplicate_blocked", "uid" to source.uid, "reason" to reason)), rejection)

        if (plan.items.size >= PlacementConfig.MAX_ITEMS) return blocked(Rejection.MAX_ITEMS, "max_items")
        val p = Duplicator.position(source, plan.items, ctx.catalog, action.snap, SiteFrame.psi0(plan.plot))
        if (outOfRange(p.x, p.z)) return blocked(Rejection.OUT_OF_RANGE, "range")
        val copy = source.copy(uid = ctx.ids.itemUid(), x = p.x, z = p.z)
        val event = Evt("item_duplicated", "src" to source.uid, "uid" to copy.uid, "x" to copy.x, "z" to copy.z)
        return PlanResult(plan.copy(items = plan.items + copy).touched(ctx), listOf(event), newUid = copy.uid)
    }

    /**
     * Clear all (FR-11): every item and every pin (water spigots, power outlets, trees…), which the tester expected it to take too.
     * The site markers, the boundary and the tapes stay.
     */
    private fun clear(plan: Plan, ctx: ReducerContext): PlanResult {
        if (plan.items.isEmpty() && plan.pins.isEmpty()) return PlanResult(plan)
        val event = Evt("items_cleared", "count" to plan.items.size, "pins" to plan.pins.size)
        return PlanResult(plan.copy(items = emptyList(), pins = emptyList()).touched(ctx), listOf(event))
    }

    /** A boundary edit: refused with its reason (FR-16), or the new plot with what that logs. */
    private fun boundary(plan: Plan, action: PlanAction, ctx: ReducerContext, edit: (Plot) -> BoundaryEdit): PlanResult =
        when (val result = edit(plan.plot)) {
            is BoundaryEdit.Refused -> refused(plan, action, result.rejection)
            is BoundaryEdit.Done -> {
                val walked =
                    if (action is PlanAction.SetBoundary) {
                        val polygon = Polygon(result.plot.vertices)
                        val finished =
                            Evt(
                                "boundary_walk_finished",
                                "vertices" to result.plot.vertices.size,
                                "area" to polygon.area(),
                                "perimeter" to polygon.perimeter(),
                            )
                        listOf(finished)
                    } else {
                        emptyList()
                    }
                PlanResult(
                    plan.copy(plot = result.plot).touched(ctx),
                    walked + PlotEvents.changed(plan.plot, result.plot) + result.events,
                )
            }
        }

    private fun refused(plan: Plan, action: PlanAction, rejection: Rejection): PlanResult =
        PlanResult(plan, listOf(Evt("plot_edit_rejected", "op" to action.undoName, "reason" to rejection)), rejection)

    private fun clearBoundary(plan: Plan, ctx: ReducerContext): PlanResult {
        if (!plan.plot.hasBoundary) return PlanResult(plan)
        val cleared = BoundaryEditor.clear(plan.plot)
        return PlanResult(plan.copy(plot = cleared).touched(ctx), PlotEvents.changed(plan.plot, cleared))
    }

    /** FR-26: rounded to 6 decimals, or cleared. */
    private fun setLocation(plan: Plan, action: PlanAction.SetLocation, ctx: ReducerContext): PlanResult {
        val location = action.location
        if (location != null && !location.inRange) return refused(plan, action, Rejection.OUT_OF_RANGE)
        val rounded = location?.let(::rounded)
        if (rounded == plan.plot.location) return PlanResult(plan)
        val plot = plan.plot.copy(location = rounded)
        return PlanResult(plan.copy(plot = plot).touched(ctx), PlotEvents.changed(plan.plot, plot))
    }

    /** FR-26: a location keeps 6 decimals. */
    private fun rounded(location: GeoPoint): GeoPoint =
        GeoPoint(round(location.lat * LOCATION_SCALE) / LOCATION_SCALE, round(location.lon * LOCATION_SCALE) / LOCATION_SCALE)

    /** FR-26: normalized to [0, 360) with one decimal, or null with no source. */
    private fun setNorth(plan: Plan, action: PlanAction.SetNorth, ctx: ReducerContext): PlanResult {
        val deg = action.deg?.let(North::normalized)
        val source = if (deg == null) NorthSource.NONE else action.source
        if (deg == plan.plot.northBearingDeg && source == plan.plot.northSource) return PlanResult(plan)
        val plot = plan.plot.copy(northBearingDeg = deg, northSource = source)
        return PlanResult(plan.copy(plot = plot).touched(ctx), PlotEvents.changed(plan.plot, plot))
    }

    /** One undo step (FR-19). If the plan can't hold every panel, nothing is placed. */
    private fun placeFenceEdge(plan: Plan, action: PlanAction.PlaceFenceEdge, ctx: ReducerContext): PlanResult {
        val vertices = plan.plot.vertices
        if (!plan.plot.hasBoundary) return refused(plan, action, Rejection.NO_BOUNDARY)
        if (action.edge !in vertices.indices) return refused(plan, action, Rejection.NOT_FOUND)
        val type = ctx.catalog[FenceConfig.TYPE_ID] ?: return refused(plan, action, Rejection.UNKNOWN_TYPE)
        val panels = FenceEdge.layout(vertices, action.edge, type.footprintW)
        if (plan.items.size + panels.size > PlacementConfig.MAX_ITEMS) return refused(plan, action, Rejection.MAX_ITEMS)
        val placed = panels.map { PlacedItem(ctx.ids.itemUid(), type.id, it.x, it.z, it.yawDeg) }
        val event = Evt("fence_edge", "edge" to action.edge, "panels" to panels.size, "length" to vertices.edgeLength(action.edge))
        return PlanResult(plan.copy(items = plan.items + placed).touched(ctx), listOf(event))
    }

    private fun addMeasurement(plan: Plan, action: PlanAction.AddMeasurement, ctx: ReducerContext): PlanResult {
        if (plan.measurements.size >= PlotConfig.MAX_MEASUREMENTS) return PlanResult(plan, rejection = Rejection.MAX_MEASUREMENTS)
        val measurement = Measurement(action.a, action.b)
        val event = Evt("measure_added", "index" to plan.measurements.size, "length" to measurement.length)
        return PlanResult(plan.copy(measurements = plan.measurements + measurement).touched(ctx), listOf(event))
    }

    private fun clearMeasurements(plan: Plan, ctx: ReducerContext): PlanResult {
        if (plan.measurements.isEmpty()) return PlanResult(plan)
        val event = Evt("measures_cleared", "count" to plan.measurements.size)
        return PlanResult(plan.copy(measurements = emptyList()).touched(ctx), listOf(event))
    }

    /** Positions round to 0.01 m and aren't snapped to the grid (FR-23). */
    private fun addPin(plan: Plan, action: PlanAction.AddPin, ctx: ReducerContext): PlanResult {
        if (plan.pins.size >= PlotConfig.MAX_PINS) return PlanResult(plan, rejection = Rejection.MAX_PINS)
        val label = validLabel(action.label) ?: return PlanResult(plan, rejection = Rejection.LABEL_INVALID)
        val at = Snap.rounded(Vec2(action.x, action.z))
        val pin = Pin(ctx.ids.pinUid(), action.kind, label, at.x, at.z)
        val event = Evt("pin_added", "uid" to pin.uid, "kind" to pin.kind)
        return PlanResult(plan.copy(pins = plan.pins + pin).touched(ctx), listOf(event), newPinUid = pin.uid)
    }

    private fun renamePin(plan: Plan, action: PlanAction.RenamePin, ctx: ReducerContext): PlanResult {
        val pin = plan.pins.firstOrNull { it.uid == action.uid } ?: return PlanResult(plan, rejection = Rejection.NOT_FOUND)
        val label = validLabel(action.label) ?: return PlanResult(plan, rejection = Rejection.LABEL_INVALID)
        val pins = plan.pins.map { if (it.uid == pin.uid) it.copy(label = label) else it }
        return PlanResult(plan.copy(pins = pins).touched(ctx), listOf(Evt("pin_renamed", "uid" to pin.uid)))
    }

    private fun deletePin(plan: Plan, action: PlanAction.DeletePin, ctx: ReducerContext): PlanResult {
        val pin = plan.pins.firstOrNull { it.uid == action.uid } ?: return PlanResult(plan, rejection = Rejection.NOT_FOUND)
        return PlanResult(plan.copy(pins = plan.pins - pin).touched(ctx), listOf(Evt("pin_deleted", "uid" to pin.uid)))
    }

    private fun setMarkers(plan: Plan, action: PlanAction.SetMarkers, ctx: ReducerContext): PlanResult {
        val distance = action.a.distanceTo(action.b)
        if (distance < AlignConfig.MARKER_MIN_SEP_M) return PlanResult(plan, rejection = Rejection.MARKERS_TOO_CLOSE)
        if (distance > AlignConfig.MARKER_MAX_SEP_M) return PlanResult(plan, rejection = Rejection.MARKERS_TOO_FAR)
        val labelA = validLabel(action.aLabel) ?: return PlanResult(plan, rejection = Rejection.LABEL_INVALID)
        val labelB = validLabel(action.bLabel) ?: return PlanResult(plan, rejection = Rejection.LABEL_INVALID)
        val markers =
            listOf(
                SiteMarker(MarkerId.A, action.a.x, action.a.z, labelA),
                SiteMarker(MarkerId.B, action.b.x, action.b.z, labelB),
            )
        return PlanResult(
            plan.copy(site = plan.site.copy(markers = markers)).touched(ctx),
            listOf(Evt("markers_set", "dist" to distance)),
        )
    }

    private fun setMarkerLabel(plan: Plan, action: PlanAction.SetMarkerLabel, ctx: ReducerContext): PlanResult {
        val label = validLabel(action.label) ?: return PlanResult(plan, rejection = Rejection.LABEL_INVALID)
        if (plan.site.marker(action.id) == null) return PlanResult(plan, rejection = Rejection.NOT_FOUND)
        val markers = plan.site.markers.map { if (it.id == action.id) it.copy(label = label) else it }
        return PlanResult(plan.copy(site = plan.site.copy(markers = markers)).touched(ctx))
    }

    private fun setMarkerAnchors(plan: Plan, action: PlanAction.SetMarkerAnchors): PlanResult {
        val markers =
            plan.site.markers.map {
                it.copy(anchorId = if (it.id == MarkerId.A) action.aId else action.bId)
            }
        return PlanResult(plan.copy(site = plan.site.copy(markers = markers)))
    }

    private fun rename(plan: Plan, action: PlanAction.Rename, ctx: ReducerContext): PlanResult {
        val name = PlanNaming.cleaned(action.name) ?: return PlanResult(plan, rejection = Rejection.NAME_INVALID)
        return PlanResult(plan.copy(name = name).touched(ctx))
    }

    private fun validLabel(label: String): String? =
        label.trim().takeIf { it.length in 1..PlacementConfig.MAX_LABEL_CHARS }

    private fun outOfRange(x: Double, z: Double): Boolean =
        abs(x) > PlacementConfig.MAX_COORD_M || abs(z) > PlacementConfig.MAX_COORD_M

    private fun Plan.replacing(item: PlacedItem): Plan = copy(items = items.map { if (it.uid == item.uid) item else it })

    private fun Plan.touched(ctx: ReducerContext): Plan = copy(updatedAtMs = ctx.clock.epochMs())

    private const val TOLERANCE = 1e-9
    private const val LOCATION_SCALE = 1e6
}
