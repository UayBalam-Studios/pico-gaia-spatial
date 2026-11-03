package com.uaybalam.gaia.core.editor

import com.uaybalam.gaia.core.catalog.Catalog
import com.uaybalam.gaia.core.catalog.CatalogItem
import com.uaybalam.gaia.core.config.PlacementConfig
import com.uaybalam.gaia.core.geom.Obb
import com.uaybalam.gaia.core.geom.Polygon
import com.uaybalam.gaia.core.geom.PolygonOps
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.plan.SiteFrame
import kotlin.math.abs
import kotlin.math.max

/** The Add pane's "+" (FR-40), pure: the nearest free grid spot around the view's target. */
object FreeSpot {
    /**
     * Site-frame grid points [stepM] apart on square rings of growing Chebyshev radius around [c0] (plan meters, already
     * snapped), each ring ordered by distance to c0, then z, then x. The first whose footprint overlaps no item and, with a
     * boundary, lies inside it wins. Null after `SEARCH_MAX_CANDIDATES`: the caller places at c0.
     */
    fun find(plan: Plan, catalog: Catalog, type: CatalogItem, yawDeg: Double, c0: Vec2, stepM: Double): Vec2? {
        val psi0 = SiteFrame.psi0(plan.plot)
        val origin = SiteFrame.toSite(c0, psi0)
        val boundary = if (plan.plot.hasBoundary) Polygon(plan.plot.vertices) else null
        val others = plan.items.mapNotNull { item -> catalog[item.typeId]?.let(item::footprint) }
        var tried = 0
        var ring = 0
        while (tried < PlacementConfig.SEARCH_MAX_CANDIDATES) {
            for ((i, j) in ringCells(ring)) {
                if (tried++ >= PlacementConfig.SEARCH_MAX_CANDIDATES) return null
                val spot = SiteFrame.toPlan(Vec2(origin.x + i * stepM, origin.z + j * stepM), psi0)
                val footprint = Obb(spot, type.footprintW / 2, type.footprintD / 2, yawDeg)
                if (others.any { it.penetration(footprint) > PlacementConfig.OVERLAP_EPS_M }) continue
                if (boundary != null && !PolygonOps.rectInside(boundary, footprint)) continue
                return spot
            }
            ring++
        }
        return null
    }

    /** The cells at Chebyshev radius [ring], by distance, then z, then x. */
    private fun ringCells(ring: Int): List<Pair<Int, Int>> {
        val cells = ArrayList<Pair<Int, Int>>()
        for (j in -ring..ring) {
            for (i in -ring..ring) {
                if (max(abs(i), abs(j)) == ring) cells += i to j
            }
        }
        return cells.sortedWith(compareBy({ it.first * it.first + it.second * it.second }, { it.second }, { it.first }))
    }
}
