package com.uaybalam.gaia.core.plan

import com.uaybalam.gaia.core.garden.MarkerId

/** The plan's two site markers (empty, or exactly A and B) and its last alignment (FR-03). */
data class Site(val markers: List<SiteMarker> = emptyList(), val lastAlignedAtMs: Long? = null) {
    val hasMarkers: Boolean get() = markers.size == 2

    fun marker(id: MarkerId): SiteMarker? = markers.firstOrNull { it.id == id }
}
