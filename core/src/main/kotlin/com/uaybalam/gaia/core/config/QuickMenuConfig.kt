package com.uaybalam.gaia.core.config

/** An item's quick menu in the garden, which a long pinch opens (2026-11-25): its panel and where it goes. */
object QuickMenuConfig {
    /** The panel: 0.48 x 0.09 m, laid out at the dock's 1600 dp per meter, so its buttons are the dock's size. */
    const val W_M = 0.48
    const val H_M = 0.09
    const val W_DP = 768
    const val H_DP = 144

    /** Hidden, it waits far below the ground, where no ray or hand can reach it. */
    const val HIDDEN_Y_M = -100.0

    /** It opens this far short of the item, but no nearer the head than [MIN_M] and no farther than [MAX_M]. */
    const val GAP_M = 0.40
    const val MIN_M = 0.45
    const val MAX_M = 0.80

    /** This far right of the line to the item, and this far below the eyes. */
    const val SIDE_M = 0.22
    const val DROP_M = 0.20
}
