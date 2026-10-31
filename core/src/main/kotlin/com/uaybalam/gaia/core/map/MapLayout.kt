package com.uaybalam.gaia.core.map

import com.uaybalam.gaia.core.config.DockConfig
import com.uaybalam.gaia.core.garden.AlignMath
import com.uaybalam.gaia.core.geom.Vec2
import kotlin.math.min

/** Plan meters to canvas units: canvas = origin + scale · R(φ)·(p − center); x to the right, y down (FR-32). */
class MapTransform(
    val originX: Double,
    val originY: Double,
    val scale: Double,
    val phiDeg: Double,
    val center: Vec2,
) {
    fun toCanvas(p: Vec2): Vec2 {
        val rotated = AlignMath.rotate(phiDeg, p - center)
        return Vec2(originX + scale * rotated.x, originY + scale * rotated.z)
    }
}

/** Map layouts (FR-32): the dock's heading-up mini-map. PLAN mode arrives with Phase 6's 2D map. */
object MapLayout {
    /** MINI: the user at the center, their heading up, [DockConfig.MINIMAP_RADIUS_M] to the rim. */
    fun mini(user: Vec2, headingDeg: Double, width: Double, height: Double): MapTransform =
        MapTransform(width / 2, height / 2, miniScale(width, height), MINI_PHI_DEG - headingDeg, user)

    /** MINI without a head pose (FR-30): centered on [center], plan-up. */
    fun miniPlanUp(center: Vec2, width: Double, height: Double): MapTransform =
        MapTransform(width / 2, height / 2, miniScale(width, height), 0.0, center)

    private fun miniScale(width: Double, height: Double): Double =
        (min(width, height) / 2 - DockConfig.MINIMAP_MARGIN_DP) / DockConfig.MINIMAP_RADIUS_M

    private const val MINI_PHI_DEG = -90.0
}
