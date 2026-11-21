package com.uaybalam.gaia.core.config

/** Garden Dock and notice placement (SP-07, FR-31, UI-22). */
object DockConfig {
    const val W_M = 0.64
    const val H_M = 0.40
    const val W_DP = 1024
    const val H_DP = 640
    const val DIST_M = 0.70
    const val DROP_M = 0.45
    const val YAW_OFFSET_DEG = -45.0
    const val TILT_DEG = 20.0
    const val FOLLOW_DIST_M = 1.5
    const val FOLLOW_ANGLE_DEG = 90.0
    const val FOLLOW_MIN_DIST_M = 0.55
    const val WALK_SPEED_MPS = 0.4
    const val WALK_WINDOW_MS = 300L
    const val STILL_MS = 800L
    const val PIN_RELEASE_DIST_M = 5.0
    const val GLIDE_MS = 400L
    const val MINIMAP_RADIUS_M = 15.0
    const val MINIMAP_HZ = 5
    const val MINIMAP_MARGIN_DP = 8.0

    /** Items in the way of the dock lose their colliders (`DockOcclusion`): their boxes grow by this much. */
    const val BLOCK_PAD_M = 0.10

    /** How far below the eye a controller is held, for the second set of sight lines to the dock. */
    const val HAND_DROP_M = 0.50

    const val NOTICE_W_M = 0.40
    const val NOTICE_H_M = 0.08
    const val NOTICE_DIST_M = 1.2
    const val NOTICE_DROP_M = 0.15
}
