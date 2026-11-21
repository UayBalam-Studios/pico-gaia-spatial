package com.uaybalam.gaia.core.config

/** Site marker and alignment tunables (FR-06, FR-07). */
object AlignConfig {
    /** A hand pinch on the ground counts only this close to the user, so they walk to each spot (F3, F6). */
    const val PINCH_MAX_M = 2.0

    /** A controller (or hand) ray reaches this far, so the user can set the markers without walking (F3, F6). */
    const val RAY_PINCH_MAX_M = 12.0
    const val MARKER_MIN_SEP_M = 3.0
    const val MARKER_GOOD_SEP_M = 10.0
    const val MARKER_MAX_SEP_M = 60.0
    const val RESIDUAL_WARN_M = 0.25
    const val SIDE_OFFER_MIN_M = 0.05
    const val ANCHOR_LOAD_TIMEOUT_MS = 8000L
    const val ANCHOR_RETRY_MS = 1000L
    const val ANCHOR_REFRESH_MS = 2000L
    const val ANCHOR_MOVE_EPS_M = 0.02
    const val ANCHOR_TURN_EPS_DEG = 0.5
}
