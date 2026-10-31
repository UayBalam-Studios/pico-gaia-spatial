package com.uaybalam.gaia.core.editor

import com.uaybalam.gaia.core.geom.Vec2

/** What a pinch means right now (FR-04). Later phases add their tools' modes. */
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

        /** Where the item shows while the drag runs (FR-10). */
        fun candidate(snap: SnapSettings): Vec2 = Snap.point(Vec2(startX + dx, startZ + dz), snap)
    }
}
