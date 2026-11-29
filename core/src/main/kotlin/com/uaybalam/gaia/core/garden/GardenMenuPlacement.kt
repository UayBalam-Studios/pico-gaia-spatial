package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.config.GardenMenuConfig
import com.uaybalam.gaia.core.geom.Angles
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Where the garden menu opens (2026-11-27): straight ahead of the head along its heading, [GardenMenuConfig.DIST_M] away and
 * [GardenMenuConfig.DROP_M] below the eyes, within reach of a hand, facing the head. It stays where it opened. Pure.
 */
object GardenMenuPlacement {
    fun place(headX: Double, headY: Double, headZ: Double, headingDeg: Double): MenuPose {
        val heading = Math.toRadians(headingDeg)
        val x = headX + GardenMenuConfig.DIST_M * cos(heading)
        val z = headZ + GardenMenuConfig.DIST_M * sin(heading)
        val yaw = Angles.normalize(Math.toDegrees(atan2(-(headX - x), headZ - z)))
        return MenuPose(x, headY - GardenMenuConfig.DROP_M, z, yaw)
    }
}
