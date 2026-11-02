package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.config.ShadowConfig
import com.uaybalam.gaia.core.geom.Hull
import com.uaybalam.gaia.core.geom.Obb
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.geom.Vec3

/** What throws a shadow: [hull] in the item's local meters, the item's base height and its footprint in the plan frame. */
class ShadowCaster(val hull: List<Vec3>, val baseM: Double, val footprint: Obb)

/** Sun shadows on the ground (FR-28). Pure, in plan meters, so they build off the main thread. */
object ShadowMath {
    /** Whether a sun at this elevation throws shadows at all. */
    fun shows(elevationDeg: Double): Boolean = elevationDeg > ShadowConfig.MIN_ELEV_DEG

    /** The 8 corners of a `PH_` box, the hull of an item with no model. */
    fun boxHull(w: Double, h: Double, d: Double): List<Vec3> =
        listOf(0.0, h).flatMap { y ->
            listOf(Vec3(-w / 2, y, -d / 2), Vec3(w / 2, y, -d / 2), Vec3(w / 2, y, d / 2), Vec3(-w / 2, y, d / 2))
        }

    /**
     * One item's shadow for a sun in direction [sun] (dP, FR-27): each hull point goes down the sun's ray to the ground, no more
     * than `MAX_LEN_M` away, and the shadow is the hull of those points and the footprint's corners.
     */
    fun polygon(caster: ShadowCaster, sun: Vec3): List<Vec2> {
        val footprint = caster.footprint
        val points = ArrayList<Vec2>(caster.hull.size + FOOTPRINT_CORNERS)
        for (p in caster.hull) {
            val at = footprint.center + footprint.xAxis * p.x + footprint.zAxis * p.z
            points += at + offset(caster.baseM + p.y, sun)
        }
        points += footprint.corners()
        return Hull.of(points)
    }

    /** Where a point [height] above the ground lands, from under it. */
    private fun offset(height: Double, sun: Vec3): Vec2 {
        val reach = Vec2(sun.x, sun.z) * (-height / sun.y)
        val length = reach.length()
        return if (length > ShadowConfig.MAX_LEN_M) reach * (ShadowConfig.MAX_LEN_M / length) else reach
    }

    private const val FOOTPRINT_CORNERS = 4
}
