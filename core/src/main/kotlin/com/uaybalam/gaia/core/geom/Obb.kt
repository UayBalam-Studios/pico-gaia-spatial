package com.uaybalam.gaia.core.geom

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * An oriented rectangle on the ground (FR-09, FR-15): half-sizes along its local axes, with yaw clockwise seen from above.
 * Local +X is (cos yaw, sin yaw) and local +Z is (−sin yaw, cos yaw).
 */
data class Obb(val center: Vec2, val halfW: Double, val halfD: Double, val yawDeg: Double) {
    val xAxis: Vec2
        get() {
            val radians = Math.toRadians(yawDeg)
            return Vec2(cos(radians), sin(radians))
        }

    val zAxis: Vec2
        get() {
            val radians = Math.toRadians(yawDeg)
            return Vec2(-sin(radians), cos(radians))
        }

    /** The four corners, in order around the rectangle. */
    fun corners(): List<Vec2> {
        val x = xAxis * halfW
        val z = zAxis * halfD
        return listOf(center - x - z, center + x - z, center + x + z, center - x + z)
    }

    /** The same rectangle, [by] meters larger on every side. */
    fun grown(by: Double): Obb = copy(halfW = halfW + by, halfD = halfD + by)

    /** The rotated bounding box's size along plan X. */
    val aabbWidth: Double
        get() = 2 * extentAlong(Vec2(1.0, 0.0))

    /** The rotated bounding box's size along plan Z. */
    val aabbDepth: Double
        get() = 2 * extentAlong(Vec2(0.0, 1.0))

    /** Half the rectangle's size along the unit vector [axis]. */
    fun extentAlong(axis: Vec2): Double = abs(axis.dot(xAxis)) * halfW + abs(axis.dot(zAxis)) * halfD

    fun contains(p: Vec2): Boolean {
        val d = p - center
        return abs(d.dot(xAxis)) <= halfW && abs(d.dot(zAxis)) <= halfD
    }

    /** The SAT penetration depth against [other]: the smallest overlap along the four axes, or 0 when they're apart. */
    fun penetration(other: Obb): Double {
        val d = other.center - center
        var smallest = Double.MAX_VALUE
        for (axis in listOf(xAxis, zAxis, other.xAxis, other.zAxis)) {
            val overlap = extentAlong(axis) + other.extentAlong(axis) - abs(d.dot(axis))
            if (overlap <= 0.0) return 0.0
            smallest = min(smallest, overlap)
        }
        return smallest
    }
}
