package com.uaybalam.gaia.core.config

/**
 * The step card (headset feedback, 2026-11-27): the site set-up's steps on a card in front of the user instead of on the dock, which
 * no longer follows them. `StepCardFollow` places it.
 */
object StepCardConfig {
    /** The panel: 0.40 x 0.36 m, laid out at the dock's 1600 dp per meter, so its text and buttons are the dock's size. */
    const val W_M = 0.40
    const val H_M = 0.36
    const val W_DP = 640
    const val H_DP = 576

    /**
     * It stands this far in front of the head, along its heading, with its center this far above the eyes: its lower edge stays above
     * the ground the user looks at up to 12 m away, and a controller's ray from the hand passes under it.
     */
    const val DIST_M = 0.85
    const val LIFT_M = 0.10

    /** It comes back in front once it has been more than this far off the heading for [AWAY_MS], or out of [MIN_M]..[MAX_M]. */
    const val AWAY_DEG = 55.0
    const val AWAY_MS = 1500L
    const val MIN_M = 0.35
    const val MAX_M = 2.5

    /** Hidden, it waits far below the ground, where no ray or hand can reach it. */
    const val HIDDEN_Y_M = -100.0
}
