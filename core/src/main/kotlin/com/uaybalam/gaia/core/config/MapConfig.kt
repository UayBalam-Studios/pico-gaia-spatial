package com.uaybalam.gaia.core.config

/** PlannerWindow's 2D plan map (FR-32 PLAN mode, UI-11b) and the scale bar. Sizes in dp (px on the PNG sheet). */
object MapConfig {
    const val PAD_DP = 24.0

    /** With nothing to show, the map fits this many meters square around the plan origin. */
    const val EMPTY_EXTENT_M = 20.0
    const val MAX_ZOOM = 4
    const val ZOOM_FACTOR = 2.0
    const val HIT_DP = 16.0
    const val SCALE_BAR_MAX_DP = 120.0
    val SCALE_STEPS_M = listOf(0.5, 1.0, 2.0, 5.0, 10.0, 20.0, 50.0, 100.0, 200.0, 500.0)
    val SCALE_STEPS_FT = listOf(1.0, 2.0, 5.0, 10.0, 20.0, 50.0, 100.0, 200.0, 500.0, 1000.0, 2000.0)

    // UI-11b's marks, in dp.
    const val PIN_DOT_DP = 12.0
    const val MARKER_FLAG_DP = 16.0
    const val BOUNDARY_STROKE_DP = 3.0
    const val ITEM_STROKE_DP = 1.0
    const val SELECTED_STROKE_DP = 3.0
    const val WARNING_STROKE_DP = 2.0
    const val MEASURE_STROKE_DP = 2.0
    const val CANDIDATE_STROKE_DP = 3.0

    /** Footprints are filled with their swatch at this alpha. */
    const val SWATCH_ALPHA = 0.80
}
