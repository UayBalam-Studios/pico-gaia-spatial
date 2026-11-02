package com.uaybalam.gaia.core.config

/** Ground check and floor plane tunables (FR-06, FR-08). */
object GroundConfig {
    const val CHECK_STEP_M = 0.02
    const val CHECK_MAX_M = 0.50
    const val PLANE_SEARCH_M = 3.0
    const val PLANE_FLOOR_MAX_DY_M = 0.30
    const val PLANES_REFRESH_MS = 500L
}
