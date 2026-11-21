package com.uaybalam.gaia.core.config

/** How a drag translation becomes a movement (FR-10). Phase 1's drag probe picks one. */
enum class DragMode { AS_REPORTED, HAND_SCALED }

/** Placing, moving, LOD, recenter and fade tunables for the garden (FR-09, FR-10, FR-29, FR-30, FR-33). */
object GardenConfig {
    const val PLACE_GAP_M = 1.0
    const val PLACE_MAX_DIST_M = 12.0

    /** A ray press and release this close together, with the controller this steady, count as a tap on the ground (`RayTap`). */
    const val RAY_TAP_MAX_MS = 700L
    /** 10° since the headset: a quick 99 ms trigger press turned the controller 7.6°; a real drag ran 733 ms and 10.2°. */
    const val RAY_TAP_MAX_TURN_DEG = 10.0

    /** A ray's reported hit this close to the ground is taken as the ground point (`RayTap`). */
    const val RAY_GROUND_EPS_M = 0.05

    /** A drag follows the ray's end only while the controller is at most this high above the ground (`RayTap.groundFromRay`). */
    const val RAY_ORIGIN_MAX_M = 3.0

    /** ...and while the ray comes down at least this much per meter. */
    const val RAY_MIN_DROP = 0.02

    const val YAW_ROUND_DEG = 15.0
    const val QUARTER_TURN_DEG = 90.0
    const val FACE_MIN_DIST_M = 0.30
    const val NUDGE_M = 0.10
    const val DY_STEP_M = 0.02
    const val DY_MAX_M = 0.50
    /** A controller ray's drag follows the ray's hit, so it moves an item as reported. */
    val DRAG_MODE = DragMode.AS_REPORTED
    const val DRAG_REACH_M = 0.6
    const val DRAG_GAIN_MAX = 8.0
    const val DRAG_MIN_M = 0.01
    const val MIN_COLLIDER_M = 0.20
    const val RENDER_RADIUS_M = 60.0
    const val LOD_DIST_M = 25.0
    const val LOD_HYST_M = 2.0
    const val LOD_EVAL_HZ = 2
    const val RECENTER_JUMP_M = 0.75
    const val RECENTER_TURN_DEG = 45.0
    const val RECENTER_WINDOW_MS = 50L
    const val HMD_STALE_MS = 500L
    const val STAGE_FADE_MS = 300L
    const val ALIGN_FADE_MS = 300L
    const val PROX_FADE_M = 1.0
    const val HEAD_CLEAR_M = 0.40
    const val WALK_FADE_RADIUS_M = 4.0
    const val FADE_EVAL_HZ = 5
    const val FADE_HOLD_MS = 500L
}
