package com.uaybalam.gaia.core.config

/**
 * The item picker (headset feedback, 2026-11-27): a tap in the garden lists the items within reach of where it landed, so the user
 * can choose one of several that overlap, move it or remove it.
 */
object PickConfig {
    /** Items whose footprint comes within this of the tap's spot on the ground are listed. */
    const val RADIUS_M = 0.75

    /** A tap on the ground (no item hit) lists the items within this of it, so a ray that just missed a small one still finds it. */
    const val GROUND_RADIUS_M = 0.40

    /** At most this many, nearest first. */
    const val MAX_ITEMS = 5

    /** The panel: 0.44 x 0.40 m, laid out at the dock's 1600 dp per meter, so its rows and buttons are the dock's size. */
    const val W_M = 0.44
    const val H_M = 0.40
    const val W_DP = 704
    const val H_DP = 640

    /** It opens between the user and the spot like the quick menu, this far right of the line to it so the items stay in view. */
    const val SIDE_M = 0.32
    const val DROP_M = 0.12
}
