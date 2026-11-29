package com.uaybalam.gaia.core.config

/**
 * The garden menu (2026-11-27): a long press on empty ground opens it in front of the user, with Leave garden, Close Gaia, Bring
 * the dock here and Hide plan. `GardenMenuPlacement` places it.
 */
object GardenMenuConfig {
    /** The panel: 0.40 x 0.24 m, laid out at the dock's 1600 dp per meter, so its buttons are the dock's size. */
    const val W_M = 0.40
    const val H_M = 0.24
    const val W_DP = 640
    const val H_DP = 384

    /** It opens this far in front of the head along its heading, its center this far below the eyes, facing the head. */
    const val DIST_M = 0.65
    const val DROP_M = 0.18

    /** Hidden, it waits far below the ground, where no ray or hand can reach it. */
    const val HIDDEN_Y_M = -100.0
}
