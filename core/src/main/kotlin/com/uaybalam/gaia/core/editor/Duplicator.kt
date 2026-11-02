package com.uaybalam.gaia.core.editor

import com.uaybalam.gaia.core.catalog.Catalog
import com.uaybalam.gaia.core.catalog.Kind
import com.uaybalam.gaia.core.config.PlacementConfig
import com.uaybalam.gaia.core.garden.AlignMath
import com.uaybalam.gaia.core.geom.Obb
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.plan.PlacedItem
import kotlin.math.ceil
import kotlin.math.floor

/**
 * Where a duplicate goes (FR-11). Fences go end to end along the panel's long axis, never snapped. Other kinds try +X, −X,
 * +Z and −Z, each past the footprint plus a gap and, with snap on, at the grid point at or beyond that offset. The first
 * spot that overlaps nothing wins; with none, the first one is used anyway. Those directions and the grid are the site frame's
 * ([psi0Deg][position], FR-24), so a copy lands on the same grid as everything else.
 */
object Duplicator {
    fun position(source: PlacedItem, items: List<PlacedItem>, catalog: Catalog, snap: SnapSettings, psi0Deg: Double = 0.0): Vec2 {
        val type = catalog[source.typeId] ?: return source.position
        val footprint = source.footprint(type)
        val candidates =
            if (type.kind == Kind.FENCE) {
                val along = footprint.xAxis * type.footprintW
                listOf(source.position + along, source.position - along)
            } else {
                offsetCandidates(footprint, snap, psi0Deg)
            }
        return candidates.firstOrNull { isFree(footprint.copy(center = it), items, catalog) } ?: candidates.first()
    }

    private fun offsetCandidates(footprint: Obb, snap: SnapSettings, psi0Deg: Double): List<Vec2> {
        val site = footprint.copy(center = AlignMath.rotate(-psi0Deg, footprint.center), yawDeg = footprint.yawDeg - psi0Deg)
        val x = site.center.x
        val z = site.center.z
        val dx = site.aabbWidth + PlacementConfig.DUP_GAP_M
        val dz = site.aabbDepth + PlacementConfig.DUP_GAP_M
        return listOf(
            Vec2(beyond(x + dx, UP, snap), along(z, snap)),
            Vec2(beyond(x - dx, DOWN, snap), along(z, snap)),
            Vec2(along(x, snap), beyond(z + dz, UP, snap)),
            Vec2(along(x, snap), beyond(z - dz, DOWN, snap)),
        ).map { AlignMath.rotate(psi0Deg, it) }
    }

    /** The grid point at or beyond [value], rounded away from the source. */
    private fun beyond(value: Double, direction: Int, snap: SnapSettings): Double {
        if (!snap.on) return Snap.snap(value, PlacementConfig.COORD_ROUND_M)
        val steps = value / snap.stepM
        return (if (direction == UP) ceil(steps - TOLERANCE) else floor(steps + TOLERANCE)) * snap.stepM + 0.0
    }

    private fun along(value: Double, snap: SnapSettings): Double =
        Snap.snap(value, if (snap.on) snap.stepM else PlacementConfig.COORD_ROUND_M)

    private fun isFree(candidate: Obb, items: List<PlacedItem>, catalog: Catalog): Boolean =
        items.none { item ->
            val type = catalog[item.typeId]
            type != null && candidate.penetration(item.footprint(type)) > PlacementConfig.OVERLAP_EPS_M
        }

    private const val UP = 1
    private const val DOWN = -1
    private const val TOLERANCE = 1e-9
}
