package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.config.QuickMenuConfig
import com.uaybalam.gaia.core.geom.Angles
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** Where an item's quick menu shows (Stage meters), and its yaw: clockwise seen from above, its front facing the head. */
data class MenuPose(val x: Double, val y: Double, val z: Double, val yawDeg: Double)

/**
 * Where a long pinch puts an item's quick menu (2026-11-25): between the user and the item, a little to the right of the line to
 * it, so the item stays in view, and within reach of a direct pinch: [QuickMenuConfig.GAP_M] short of the item, but between
 * [QuickMenuConfig.MIN_M] and [QuickMenuConfig.MAX_M] from the head, [QuickMenuConfig.DROP_M] below the eyes, facing the head. It
 * stays where it opened. An item right under the head puts it along the heading. The item picker (2026-11-27) opens the same way
 * at its own [side] and [drop]. Pure.
 */
object QuickMenuPlacement {
    fun place(
        headX: Double,
        headY: Double,
        headZ: Double,
        headingDeg: Double,
        itemX: Double,
        itemZ: Double,
        side: Double = QuickMenuConfig.SIDE_M,
        drop: Double = QuickMenuConfig.DROP_M,
    ): MenuPose {
        var dx = itemX - headX
        var dz = itemZ - headZ
        var dist = hypot(dx, dz)
        if (dist < MIN_DIR_M) {
            val heading = Math.toRadians(headingDeg)
            dx = cos(heading)
            dz = sin(heading)
            dist = 0.0
        } else {
            dx /= dist
            dz /= dist
        }
        val out = (dist - QuickMenuConfig.GAP_M).coerceIn(QuickMenuConfig.MIN_M, QuickMenuConfig.MAX_M)
        // Right of the line to the item: facing -Z, right is +X.
        val rightX = -dz
        val rightZ = dx
        val x = headX + dx * out + rightX * side
        val z = headZ + dz * out + rightZ * side
        val yaw = Angles.normalize(Math.toDegrees(atan2(-(headX - x), headZ - z)))
        return MenuPose(x, headY - drop, z, yaw)
    }

    private const val MIN_DIR_M = 1e-6
}
