package com.uaybalam.gaia.core.plan

import com.uaybalam.gaia.core.editor.SnapSettings
import com.uaybalam.gaia.core.garden.MarkerId
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.money.Region
import com.uaybalam.gaia.core.units.UnitSystem

/** How an item got placed (`item_placed source`). */
enum class PlaceSource(val evt: String) { PINCH("pinch"), HERE("here"), MAP("map"), CENTER("center"), DEBUG("debug") }

/** How an item moved (`item_moved how`). */
enum class MoveHow(val evt: String) { TAP("tap"), DRAG("drag"), NUDGE("nudge"), HERE("here"), MAP("map") }

/**
 * A change to a plan (FR-03). This phase has the item and site actions; the boundary, pin and measurement ones arrive with
 * their phases. [undoName] is the snake_case name undo and redo report (FR-12), or null when undo doesn't record it.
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

    data object ClearItems : PlanAction {
        override val undoName get() = "clear_items"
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
