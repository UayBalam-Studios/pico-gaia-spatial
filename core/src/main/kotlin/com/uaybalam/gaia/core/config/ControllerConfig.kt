package com.uaybalam.gaia.core.config

/** The garden's controller buttons (`ControllerMap`, headset feedback 2026-11-21). */
object ControllerConfig {
    /** The right thumbstick counts as pushed past this, and as let go below [STICK_OFF], so it doesn't flicker at the edge. */
    const val STICK_ON = 0.6
    const val STICK_OFF = 0.3

    /** A stick held over: its command repeats after [REPEAT_DELAY_MS], then every [REPEAT_MS]. */
    const val REPEAT_DELAY_MS = 450L
    const val REPEAT_MS = 220L
}
