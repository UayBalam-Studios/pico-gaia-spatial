package com.uaybalam.gaia.core.editor

import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.plan.PinKind

/** What a pinch means right now (FR-04). Phase 6 adds IMPORT_PREVIEW. */
sealed interface EditorMode {
    val name: String

    data object Idle : EditorMode {
        override val name get() = "IDLE"
    }

    data class Armed(val typeId: String) : EditorMode {
        override val name get() = "ARMED"
    }

    data class Moving(val uid: String) : EditorMode {
        override val name get() = "MOVING"
    }

    /** A drag in progress: where it started, and the raw total in plan meters. */
    data class Dragging(val uid: String, val startX: Double, val startZ: Double, val dx: Double = 0.0, val dz: Double = 0.0) :
        EditorMode {
        override val name get() = "DRAGGING"

        /** Where the item lands when the drag ends (FR-10), on the site frame's grid (FR-24). */
        fun candidate(snap: SnapSettings, psi0Deg: Double = 0.0): Vec2 = Snap.point(live(), snap, psi0Deg)

        /** Where the item shows while the drag runs: off the grid, so it follows the hand or ray smoothly (headset feedback). */
        fun live(): Vec2 = Vec2(startX + dx, startZ + dz)
    }

    /** Walking the property line (FR-17): the corners so far, and when Cancel's first tap came, if it's waiting for a second. */
    data class Walking(val points: List<Vec2> = emptyList(), val cancelArmedAtMs: Long? = null) : EditorMode {
        override val name get() = "WALKING"
    }

    /** The Measure tool (FR-21): the tape's first end, once it's set. */
    data class Measuring(val pendingA: Vec2? = null) : EditorMode {
        override val name get() = "MEASURING"
    }

    /** The Pins tool with a kind chosen (FR-23). */
    data class Pinning(val kind: PinKind) : EditorMode {
        override val name get() = "PINNING"
    }

    /** Move corner: the next pinch is where corner [index] goes (FR-16). */
    data class MovingCorner(val index: Int) : EditorMode {
        override val name get() = "MOVING_CORNER"
    }
}
