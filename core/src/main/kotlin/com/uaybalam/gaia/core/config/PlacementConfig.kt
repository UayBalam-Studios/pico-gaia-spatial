package com.uaybalam.gaia.core.config

/** Item limits and overlap rules (FR-03, FR-09, FR-11). */
object PlacementConfig {
    const val MAX_ITEMS = 200
    const val MAX_COORD_M = 1000.0
    const val OVERLAP_EPS_M = 0.01
    const val DUP_GAP_M = 0.10
    const val SEARCH_MAX_CANDIDATES = 400
    const val MAX_LABEL_CHARS = 32
    const val COORD_ROUND_M = 0.01
}
