package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.config.DragMode
import com.uaybalam.gaia.core.config.GardenConfig
import com.uaybalam.gaia.core.editor.Snap
import com.uaybalam.gaia.core.editor.SnapSettings
import com.uaybalam.gaia.core.geom.Angles
import com.uaybalam.gaia.core.geom.Obb
import com.uaybalam.gaia.core.geom.Vec2
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToLong
import kotlin.math.sin

/** A spot and a yaw for a new item. */
data class Placement(val x: Double, val z: Double, val yawDeg: Double)

/**
 * Placing in the garden (FR-09, FR-10), in plan meters. [psi0Deg][faceUser] is the site frame's turn (FR-42): yaws round to
 * 15° steps in that frame.
 */
object PlaceMath {
    /** The yaw that points an item's local +Z at the user. Very close to the user, it follows their heading instead. */
    fun faceUser(p: Vec2, user: UserPose, psi0Deg: Double = 0.0): Double {
        val v = user.position - p
        if (v.length() < GardenConfig.FACE_MIN_DIST_M) return facingAway(user.headingDeg, psi0Deg)
        return roundYaw(Math.toDegrees(atan2(-v.x, v.z)), psi0Deg)
    }

    /** "Place here": in front of the user, the footprint's near edge about [GardenConfig.PLACE_GAP_M] from their feet. */
    fun placeHere(user: UserPose, w: Double, d: Double, snap: SnapSettings, psi0Deg: Double = 0.0): Placement {
        val yaw = facingAway(user.headingDeg, psi0Deg)
        val p = bringHere(user, w, d, yaw, snap, psi0Deg)
        return Placement(p.x, p.z, yaw)
    }

    /** The Place here point for a footprint at [yawDeg]. */
    fun bringHere(user: UserPose, w: Double, d: Double, yawDeg: Double, snap: SnapSettings, psi0Deg: Double = 0.0): Vec2 {
        val radians = Math.toRadians(user.headingDeg)
        val forward = Vec2(cos(radians), sin(radians))
        val h = Obb(Vec2.ZERO, w / 2, d / 2, yawDeg).extentAlong(forward)
        return Snap.point(user.position + forward * (GardenConfig.PLACE_GAP_M + h), snap, psi0Deg)
    }

    /** How much a drag's translation counts (FR-10), by [distanceM] from the user to the item. */
    fun dragGain(distanceM: Double, mode: DragMode = GardenConfig.DRAG_MODE): Double =
        when (mode) {
            DragMode.AS_REPORTED -> 1.0
            DragMode.HAND_SCALED -> (distanceM / GardenConfig.DRAG_REACH_M).coerceIn(1.0, GardenConfig.DRAG_GAIN_MAX)
        }

    /**
     * A drag's gain by its input (FR-10): a ray's fallback deltas by [GardenConfig.DRAG_MODE], a direct pinch by
     * [GardenConfig.DIRECT_DRAG_MODE], and gaze and pinch by [handMode] times [handScale], which stays slow and steady by default
     * (the tester, 2026-11-24).
     */
    fun inputGain(
        input: PressInput,
        distanceM: Double,
        handMode: DragMode = GardenConfig.HAND_DRAG_MODE,
        handScale: Double = GardenConfig.HAND_DRAG_SCALE,
    ): Double =
        when (input) {
            PressInput.RAY -> dragGain(distanceM, GardenConfig.DRAG_MODE)
            PressInput.GAZE -> dragGain(distanceM, handMode) * handScale
            PressInput.DIRECT -> dragGain(distanceM, GardenConfig.DIRECT_DRAG_MODE)
        }

    private fun facingAway(headingDeg: Double, psi0Deg: Double): Double =
        roundYaw(headingDeg + GardenConfig.QUARTER_TURN_DEG, psi0Deg)

    private fun roundYaw(yawDeg: Double, psi0Deg: Double): Double {
        val step = GardenConfig.YAW_ROUND_DEG
        return Angles.normalize(psi0Deg + ((yawDeg - psi0Deg) / step).roundToLong() * step)
    }
}
