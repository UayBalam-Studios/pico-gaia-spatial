package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.config.GardenConfig
import com.uaybalam.gaia.core.geom.Quat
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.geom.Vec3
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sqrt

/**
 * A controller's trigger on the ground (headset feedback, 2026-11-20). On the headset a press on the ground a few meters away came
 * back as a drag, never a tap: between press and release the hand moved the ray a few centimeters there, past the system's tap
 * slop, while the same press on the nearby dock stays a tap. So `GardenGestures` watches the ray's raw press and release, and a
 * short, steady one on the ground counts as a tap at the press. Pure; Stage meters.
 */
object RayTap {
    /** A press and its release are a tap when they're at most [GardenConfig.RAY_TAP_MAX_MS] apart and the controller turned little. */
    fun isTap(durationMs: Long, turnDeg: Double): Boolean =
        durationMs in 0..GardenConfig.RAY_TAP_MAX_MS && turnDeg <= GardenConfig.RAY_TAP_MAX_TURN_DEG

    /** How far the controller turned between two orientations, in degrees, whatever frame both are in. */
    fun turnDeg(a: Quat, b: Quat): Double {
        val dot = abs(a.x * b.x + a.y * b.y + a.z * b.z + a.w * b.w)
        val na = a.x * a.x + a.y * a.y + a.z * a.z + a.w * a.w
        val nb = b.x * b.x + b.y * b.y + b.z * b.z + b.w * b.w
        if (na <= 0.0 || nb <= 0.0) return 0.0
        return Math.toDegrees(2 * acos(min(1.0, dot / sqrt(na * nb))))
    }

    /**
     * Where the press meets the ground at [groundY]: the system reports [hit] on the ground collider's top. A hit farther than
     * [GardenConfig.RAY_GROUND_EPS_M] from the ground landed on something else (a panel, the sky) and is null, so a press meant for
     * the dock can never drop a marker.
     */
    fun groundPoint(hit: Vec3, groundY: Double): Vec2? =
        if (abs(hit.y - groundY) <= GardenConfig.RAY_GROUND_EPS_M) Vec2(hit.x, hit.z) else null

    /**
     * Where the controller's ray meets the ground at [groundY]: [origin] is the controller and [direction] the way it points, in
     * Stage meters. A drag uses it so the item follows the ray's end. Null when the controller isn't plausibly in a hand above the
     * ground (more than [GardenConfig.RAY_ORIGIN_MAX_M] up, or below it), when the ray doesn't come down at least
     * [GardenConfig.RAY_MIN_DROP] per meter, or when it lands more than [GardenConfig.PLACE_MAX_DIST_M] away.
     */
    fun groundFromRay(origin: Vec3, direction: Vec3, groundY: Double): Vec2? {
        val height = origin.y - groundY
        if (height <= 0.0 || height > GardenConfig.RAY_ORIGIN_MAX_M) return null
        val length = sqrt(direction.x * direction.x + direction.y * direction.y + direction.z * direction.z)
        if (length <= 0.0) return null
        val down = -direction.y / length
        if (down < GardenConfig.RAY_MIN_DROP) return null
        val t = height / down
        val dx = direction.x / length * t
        val dz = direction.z / length * t
        if (hypot(dx, dz) > GardenConfig.PLACE_MAX_DIST_M) return null
        return Vec2(origin.x + dx, origin.z + dz)
    }
}
