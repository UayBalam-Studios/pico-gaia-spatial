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
    // Worked out once: the placement rules read the axes for every pair of items (FR-20).
    val xAxis: Vec2 = Vec2(cos(Math.toRadians(yawDeg)), sin(Math.toRadians(yawDeg)))

    val zAxis: Vec2 = Vec2(-xAxis.z, xAxis.x)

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

    /** How far [p] is from the rectangle; 0 inside it (FR-32's hit test). */
    fun distanceTo(p: Vec2): Double {
        val d = p - center
        val outX = (abs(d.dot(xAxis)) - halfW).coerceAtLeast(0.0)
        val outZ = (abs(d.dot(zAxis)) - halfD).coerceAtLeast(0.0)
        return kotlin.math.hypot(outX, outZ)
    }

    /** The SAT penetration depth against [other]: the smallest overlap along the four axes, or 0 when they're apart. */
    fun penetration(other: Obb): Double {
        val d = other.center - center
        val alongX = overlapAlong(xAxis, other, d)
        if (alongX <= 0.0) return 0.0
        val alongZ = overlapAlong(zAxis, other, d)
        if (alongZ <= 0.0) return 0.0
        val alongOtherX = overlapAlong(other.xAxis, other, d)
        if (alongOtherX <= 0.0) return 0.0
        val alongOtherZ = overlapAlong(other.zAxis, other, d)
        if (alongOtherZ <= 0.0) return 0.0
        return min(min(alongX, alongZ), min(alongOtherX, alongOtherZ))
    }

    private fun overlapAlong(axis: Vec2, other: Obb, d: Vec2): Double = extentAlong(axis) + other.extentAlong(axis) - abs(d.dot(axis))
}
