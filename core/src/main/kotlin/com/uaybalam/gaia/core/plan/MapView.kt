package com.uaybalam.gaia.core.plan

/** The indoor view's saved state (FR-03; Phase 6 uses it). */
data class MapView(
    val zoomLevel: Int = 0,
    val centerX: Double = 0.0,
    val centerZ: Double = 0.0,
    val northUp: Boolean = false,
    val azimuthDeg: Double = DEFAULT_AZIMUTH,
    val elevationDeg: Double = DEFAULT_ELEVATION,
) {
    private companion object {
        const val DEFAULT_AZIMUTH = 52.0
        const val DEFAULT_ELEVATION = 33.0
    }
}
