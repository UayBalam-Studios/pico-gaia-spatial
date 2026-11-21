package com.uaybalam.gaia.core.plan

import com.uaybalam.gaia.core.editor.SnapSettings
import com.uaybalam.gaia.core.garden.MarkerId
import com.uaybalam.gaia.core.geo.GeoPoint
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.money.Region
import com.uaybalam.gaia.core.units.UnitSystem

/** How an item got placed (`item_placed source`). */
enum class PlaceSource(val evt: String) { PINCH("pinch"), HERE("here"), MAP("map"), CENTER("center"), DEBUG("debug") }

/** How an item moved (`item_moved how`). */
enum class MoveHow(val evt: String) { TAP("tap"), DRAG("drag"), NUDGE("nudge"), HERE("here"), MAP("map") }

/**
 * A change to a plan (FR-03). [undoName] is the snake_case name undo, redo and `plot_edit_rejected` report (FR-12, FR-16), or null
 * when undo doesn't record it.
 */
sealed interface PlanAction {
    val undoName: String? get() = null

    data class PlaceItem(
        val typeId: String,
        val x: Double,
        val z: Double,
        val yawDeg: Double,
        val source: PlaceSource,
        val distM: Double? = null,
    ) : PlanAction {
        override val undoName get() = "place_item"
    }

    data class MoveItem(val uid: String, val x: Double, val z: Double, val how: MoveHow) : PlanAction {
        override val undoName get() = "move_item"
    }

    data class RotateItem(val uid: String, val deltaDeg: Double) : PlanAction {
        override val undoName get() = "rotate_item"
    }

    data class SetItemYaw(val uid: String, val yawDeg: Double) : PlanAction {
        override val undoName get() = "set_item_yaw"
    }

    data class RaiseItem(val uid: String, val deltaM: Double) : PlanAction {
        override val undoName get() = "raise_item"
    }

    data class DeleteItem(val uid: String) : PlanAction {
        override val undoName get() = "delete_item"
    }

    data class DuplicateItem(val uid: String, val snap: SnapSettings) : PlanAction {
        override val undoName get() = "duplicate_item"
    }

    /** Clear all: every item and every pin, one undo step. */
    data object ClearItems : PlanAction {
        override val undoName get() = "clear_items"
    }

    data class PlaceFenceEdge(val edge: Int) : PlanAction {
        override val undoName get() = "place_fence_edge"
    }

    data class SetRect(val w: Double, val d: Double, val source: PlotSource = PlotSource.TYPED) : PlanAction {
        override val undoName get() = "set_rect"
    }

    data class SetBoundary(val vertices: List<Vec2>) : PlanAction {
        override val undoName get() = "set_boundary"
    }

    data class MoveVertex(val i: Int, val x: Double, val z: Double, val snapM: Double) : PlanAction {
        override val undoName get() = "move_vertex"
    }

    data class InsertVertex(val edge: Int) : PlanAction {
        override val undoName get() = "insert_vertex"
    }

    data class DeleteVertex(val i: Int) : PlanAction {
        override val undoName get() = "delete_vertex"
    }

    data class SetEdgeLength(val edge: Int, val length: Double) : PlanAction {
        override val undoName get() = "set_edge_length"
    }

    data class TransformBoundary(val psiDeg: Double, val tx: Double, val tz: Double) : PlanAction {
        override val undoName get() = "transform_boundary"
    }

    data object ClearBoundary : PlanAction {
        override val undoName get() = "clear_boundary"
    }

    /** FR-37's "Use this boundary": the imported boundary, where it came from, its location and north 0, in one undo step. */
    data class ReplaceBoundary(val vertices: List<Vec2>, val info: ImportInfo, val location: GeoPoint) : PlanAction {
        override val undoName get() = "replace_boundary"
    }

    data class SetLocation(val location: GeoPoint?) : PlanAction {
        override val undoName get() = "set_location"
    }

    data class SetNorth(val deg: Double?, val source: NorthSource) : PlanAction {
        override val undoName get() = "set_north"
    }

    data class AddMeasurement(val a: Vec2, val b: Vec2) : PlanAction {
        override val undoName get() = "add_measurement"
    }

    data object ClearMeasurements : PlanAction {
        override val undoName get() = "clear_measurements"
    }

    data class AddPin(val kind: PinKind, val label: String, val x: Double, val z: Double) : PlanAction {
        override val undoName get() = "add_pin"
    }

    data class RenamePin(val uid: String, val label: String) : PlanAction {
        override val undoName get() = "rename_pin"
    }

    data class DeletePin(val uid: String) : PlanAction {
        override val undoName get() = "delete_pin"
    }

    data class RestoreContent(val content: PlanContent) : PlanAction {
        override val undoName get() = "restore_content"
    }

    data class SetMarkers(val a: Vec2, val aLabel: String, val b: Vec2, val bLabel: String) : PlanAction

    data class SetMarkerLabel(val id: MarkerId, val label: String) : PlanAction

    data class SetMarkerAnchors(val aId: String?, val bId: String?) : PlanAction

    data class TouchAligned(val atMs: Long) : PlanAction

    data class Rename(val name: String) : PlanAction

    data class SetUnits(val units: UnitSystem) : PlanAction

    data class SetRegion(val region: Region) : PlanAction

    data class SetSun(val sun: SunSettings) : PlanAction

    data class SetMap(val map: MapView) : PlanAction
}
