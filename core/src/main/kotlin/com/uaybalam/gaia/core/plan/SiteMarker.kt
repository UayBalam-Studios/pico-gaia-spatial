package com.uaybalam.gaia.core.plan

import com.uaybalam.gaia.core.garden.MarkerId

/** A real landmark the plan is pinned to, in plan meters (D-08). */
data class SiteMarker(val id: MarkerId, val x: Double, val z: Double, val label: String, val anchorId: String? = null)
