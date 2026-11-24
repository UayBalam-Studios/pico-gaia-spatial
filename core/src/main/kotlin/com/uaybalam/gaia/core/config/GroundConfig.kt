package com.uaybalam.gaia.core.config

/** Ground check and floor plane tunables (FR-06, FR-08). */
object GroundConfig {
    const val CHECK_STEP_M = 0.02
    const val CHECK_MAX_M = 0.50
    const val PLANE_SEARCH_M = 3.0
    const val PLANE_FLOOR_MAX_DY_M = 0.30
    const val PLANES_REFRESH_MS = 500L

    /**
     * A floor the head isn't between these heights above can't be the floor (`GroundModel.fromHead`). On the headset (2026-11-24)
     * the Stage's origin, which Gaia takes as the floor, once came at head height: the head read 0.22 m below it, the floor plane
     * sat above the dock, and every pinch and trigger meant for the dock hit the floor instead.
     */
    const val MIN_EYE_M = 1.0
    const val MAX_EYE_M = 2.4

    /** Where the floor goes then: this far below the eyes, a standing adult's. The ground check moves it ±[CHECK_MAX_M] from there. */
    const val ASSUMED_EYE_M = 1.60
}
