package com.uaybalam.gaia.core.editor

import com.uaybalam.gaia.core.config.EditorConfig
import com.uaybalam.gaia.core.geom.Angles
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

    /**
     * A two-hand twist in progress (2026-11-25): the item's yaw when it began and the raw total since, in degrees. One undo step
     * when it ends, on 15° steps of the site frame with snap on (`EditorConfig.ROTATE_SMALL_DEG`).
     */
    data class Twisting(val uid: String, val startYawDeg: Double, val deltaDeg: Double = 0.0) : EditorMode {
        override val name get() = "TWISTING"

        /** The yaw the item shows while the twist runs: off the steps, so it follows the hands smoothly. */
        fun live(): Double = Angles.normalize(startYawDeg + deltaDeg)

        /** Where the yaw lands when the twist ends. */
        fun candidate(snap: Boolean, psi0Deg: Double): Double =
            if (snap) {
                Angles.normalize(psi0Deg + Snap.snap(Angles.normalize(live() - psi0Deg), EditorConfig.ROTATE_SMALL_DEG))
            } else {
                live()
            }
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
