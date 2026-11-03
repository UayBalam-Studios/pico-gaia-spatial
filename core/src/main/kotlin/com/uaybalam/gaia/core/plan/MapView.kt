package com.uaybalam.gaia.core.plan

import com.uaybalam.gaia.core.config.PreviewConfig

/**
 * PlannerWindow's view, saved with the plan (FR-03): the zoom level and the center (the 3D preview's target) in plan meters,
 * the 2D map's north-up, and the 3D preview's azimuth and elevation (D-48). A file without the last two reads 52 and 33.
 */
data class MapView(
    val zoomLevel: Int = 0,
    val centerX: Double = 0.0,
    val centerZ: Double = 0.0,
    val northUp: Boolean = false,
    val azimuthDeg: Double = PreviewConfig.DEFAULT_AZIM_DEG,
    val elevationDeg: Double = PreviewConfig.DEFAULT_ELEV_DEG,
) {
    /** A plan that has never been viewed: the view fits the plan instead (FR-43, FR-32). */
    val isUnset: Boolean get() = this == MapView()
}
