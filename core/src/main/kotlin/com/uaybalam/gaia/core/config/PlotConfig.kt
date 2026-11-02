package com.uaybalam.gaia.core.config

/** Boundary, measurement and pin limits (FR-15, FR-16, FR-21, FR-23, D-43). */
object PlotConfig {
    const val MIN_AREA_M2 = 1.0
    const val MIN_SIDE_M = 1.0
    const val MAX_SIDE_M = 1000.0
    const val MIN_VERTICES = 3
    const val MAX_VERTICES = 64
    const val MIN_EDGE_M = 0.10
    const val MAX_EDGE_M = 1000.0
    const val BOUNDARY_SNAP_M = 0.10
    const val GARDEN_SNAP_M = 0.01
    const val RECT_ROUND_M = 0.01
    const val MAX_MEASUREMENTS = 20
    const val MAX_PINS = 50
}
