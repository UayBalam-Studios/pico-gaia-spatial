package com.uaybalam.gaia.core.preview

import com.uaybalam.gaia.core.config.PreviewConfig
import com.uaybalam.gaia.core.garden.AlignMath
import com.uaybalam.gaia.core.geom.Angles
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.geom.Vec3
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/** The camera's axes in the site frame (FR-43): [r] right, [u] up, and [c] from the target toward the viewer. */
data class ViewBasis(val r: Vec3, val u: Vec3, val c: Vec3) {
    /** A site-frame offset from the target in view coordinates: x right, y up, z toward the user. */
    fun toView(p: Vec3): Vec3 = Vec3(p dot r, p dot u, p dot c)

    /** The inverse of [toView]: the axes are orthonormal. */
    fun fromView(v: Vec3): Vec3 = r * v.x + u * v.y + c * v.z
}

/** The preview's orbit camera (FR-43, D-48), pure. */
object PreviewCamera {
    fun basis(azimuthDeg: Double, elevationDeg: Double): ViewBasis {
        val a = Math.toRadians(azimuthDeg)
        val e = Math.toRadians(elevationDeg)
        val c = Vec3(sin(a) * cos(e), sin(e), cos(a) * cos(e))
        val f = c * -1.0
        val r = (f cross Vec3.UP).normalized()
        return ViewBasis(r, r cross f, c)
    }

    fun clampElevation(deg: Double): Double = deg.coerceIn(PreviewConfig.MIN_ELEV_DEG, PreviewConfig.MAX_ELEV_DEG)

    /** Turn the view left (−1) or right (+1). */
    fun turned(azimuthDeg: Double, direction: Int): Double = Angles.normalize(azimuthDeg + direction * PreviewConfig.TURN_STEP_DEG)

    /** A pinch-drag on empty ground, [dxDp] and [dyDp] its translation in dp with y down: it turns and tilts. */
    fun dragged(azimuthDeg: Double, elevationDeg: Double, dxDp: Double, dyDp: Double): Pair<Double, Double> =
        Angles.normalize(azimuthDeg - dxDp * PreviewConfig.TURN_DEG_PER_DP) to
            clampElevation(elevationDeg + dyDp * PreviewConfig.TILT_DEG_PER_DP)

    /** The compass arrow's angle, clockwise from up, for [north] (a site-frame direction on the ground). */
    fun compassDeg(north: Vec2, basis: ViewBasis): Double {
        val n = Vec3(north.x, 0.0, north.z)
        return Math.toDegrees(atan2(n dot basis.r, n dot basis.u))
    }

    /**
     * The nudge pad's ↑ on the plan (FR-40): the view's forward direction on the ground, (−c.x, −c.z) in the site frame,
     * as a heading (atan2 of z over x) in plan degrees.
     */
    fun forwardHeadingDeg(azimuthDeg: Double, psi0Deg: Double): Double {
        val a = Math.toRadians(azimuthDeg)
        val plan = AlignMath.rotate(psi0Deg, Vec2(-sin(a), -cos(a)))
        return Math.toDegrees(atan2(plan.z, plan.x))
    }

    /** The azimuth that puts [north] up the screen (a pinch on the compass). */
    fun northUpAzimuth(north: Vec2): Double = Angles.normalize(Math.toDegrees(atan2(-north.x, -north.z)))
}
