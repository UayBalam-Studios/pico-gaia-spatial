package com.uaybalam.gaia.core.garden

import kotlin.math.sqrt

/**
 * A two-hand twist's turn, from the system's rotation (2026-11-25): it reports each event's rotation as an angle about an axis,
 * kept to the vertical. The yaw delta is the angle times how vertical the axis is, with the sign the headset settles
 * (`PlatformConfig.TWIST_YAW_SIGN`), so a twist about a tilted axis turns the item by its vertical part only. Pure.
 */
object TwistMath {
    fun yawDelta(degree: Double, axisX: Double, axisY: Double, axisZ: Double, sign: Double): Double {
        val length = sqrt(axisX * axisX + axisY * axisY + axisZ * axisZ)
        if (length <= 0.0 || degree.isNaN()) return 0.0
        return sign * degree * axisY / length
    }
}
