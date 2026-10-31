package com.uaybalam.gaia.core.geom

import kotlin.math.hypot

/** A point or direction on the ground, in meters (TECH-04: `:core` keeps its own math types). */
data class Vec2(val x: Double, val z: Double) {
    operator fun plus(o: Vec2) = Vec2(x + o.x, z + o.z)

    operator fun minus(o: Vec2) = Vec2(x - o.x, z - o.z)

    operator fun times(s: Double) = Vec2(x * s, z * s)

    fun length(): Double = hypot(x, z)

    fun dot(o: Vec2): Double = x * o.x + z * o.z

    fun distanceTo(o: Vec2): Double = hypot(x - o.x, z - o.z)

    companion object {
        val ZERO = Vec2(0.0, 0.0)
    }
}
