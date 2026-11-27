package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.config.GridConfig
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.plan.Plan

/** Where the garden's bounds come from (`garden_bounds source`). */
enum class BoundsSource(val evt: String) {
    /** The plan's boundary: walked, typed, imported or fitted. */
    BOUNDARY("boundary"),

    /** No boundary yet: the square the two site markers span. */
    MARKERS("markers"),
}

/** The garden's bounds on the plan, in plan meters, around in order. */
data class GardenBounds(val polygon: List<Vec2>, val source: BoundsSource)

/**
 * Where the garden ends, so the ground grid keeps to it instead of running past the markers (headset feedback, 2026-11-27). The
 * boundary when the plan has one. Without, the two site markers: a square along the line from A to B, as long as they're apart, with
 * A and B in the middle of two opposite sides, so the grid stops at each marker and reaches half that distance to either side
 * ([GridConfig.MARKER_BOUNDS_DEPTH_RATIO]). Nothing is stored: walking a boundary replaces it. Pure.
 */
object GardenBoundsRule {
    fun of(plan: Plan): GardenBounds? {
        if (plan.plot.hasBoundary) return GardenBounds(plan.plot.vertices, BoundsSource.BOUNDARY)
        val a = plan.site.marker(MarkerId.A) ?: return null
        val b = plan.site.marker(MarkerId.B) ?: return null
        return fromMarkers(Vec2(a.x, a.z), Vec2(b.x, b.z))
    }

    /** The square A and B span, or null when they're on top of each other. */
    fun fromMarkers(a: Vec2, b: Vec2): GardenBounds? {
        val along = b - a
        val length = along.length()
        if (length < MIN_SEPARATION_M) return null
        // Half the depth, across the line from A to B.
        val across = Vec2(-along.z, along.x) * (GridConfig.MARKER_BOUNDS_DEPTH_RATIO / 2)
        return GardenBounds(listOf(a - across, b - across, b + across, a + across), BoundsSource.MARKERS)
    }

    private const val MIN_SEPARATION_M = 0.01
}
