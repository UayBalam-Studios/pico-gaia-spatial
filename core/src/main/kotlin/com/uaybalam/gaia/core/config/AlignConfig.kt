package com.uaybalam.gaia.core.config

/** Site marker and alignment tunables (FR-06, FR-07). */
object AlignConfig {
    /**
     * A tap on the ground reaches this far, so the user sets the markers and corners without walking (F3, F6): the headset's cable
     * to its battery makes walking between them awkward. It holds for a look and a pinch as for a controller's ray (2026-11-23).
     */
    const val RAY_PINCH_MAX_M = 12.0
    const val MARKER_MIN_SEP_M = 3.0
    const val MARKER_GOOD_SEP_M = 10.0
    const val MARKER_MAX_SEP_M = 60.0
    const val RESIDUAL_WARN_M = 0.25

    /**
     * No more Try again or Use anyway (headset feedback, 2026-11-27): two taps that miss the saved markers by up to this much line
     * the plan up anyway, with a notice, and more than this means the wrong spots, so the steps start again at the first one.
     */
    const val RESIDUAL_RETRY_M = 1.0
    const val SIDE_OFFER_MIN_M = 0.05
    const val ANCHOR_LOAD_TIMEOUT_MS = 8000L
    const val ANCHOR_RETRY_MS = 1000L
    const val ANCHOR_REFRESH_MS = 2000L
    const val ANCHOR_MOVE_EPS_M = 0.02
    const val ANCHOR_TURN_EPS_DEG = 0.5
}
