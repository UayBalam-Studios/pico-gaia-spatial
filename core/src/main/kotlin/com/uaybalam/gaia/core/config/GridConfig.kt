package com.uaybalam.gaia.core.config

/** The ground grid and snapping (SP-03, FR-24). */
object GridConfig {
    /** The ground check's grid, and the placing grid of a plan with neither a boundary nor markers, around the user. */
    const val GRID_RADIUS_M = 4.0

    /**
     * The garden's bounds (2026-11-27, `GardenBoundsRule`): without a boundary, the markers span a square as deep across the line
     * from A to B as this times their distance, half to each side.
     */
    const val MARKER_BOUNDS_DEPTH_RATIO = 1.0

    /** A grid kept to the bounds is built once for them, with at most this many lines each way; a wider one skips snap lines. */
    const val MAX_LINES_PER_AXIS = 300

    /** The bounds' outline when the markers make them: dashes this wide, long and apart, just above the grid. */
    const val BOUNDS_LINE_WIDTH_M = 0.035
    const val BOUNDS_DASH_M = 0.40
    const val BOUNDS_GAP_M = 0.20
    const val BOUNDS_LIFT_M = 0.004
    const val CHECK_GRID_STEP_M = 0.5
    const val MIN_LINE_STEP_M = 0.25
    const val REBUILD_MOVE_M = 1.0
    const val LINE_WIDTH_M = 0.01
    const val LINE_LIFT_M = 0.002

    const val SNAP_ON = true
    const val STEP_METRIC_M = 0.25
    const val STEP_IMPERIAL_FT = 1.0
    val STEPS_METRIC_M = listOf(0.10, 0.25, 0.50, 1.00)
    val STEPS_IMPERIAL_FT = listOf(0.5, 1.0, 2.0, 3.0)
}
