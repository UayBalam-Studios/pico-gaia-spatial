package com.uaybalam.gaia.core.geom

import kotlin.math.abs

/** The bounding box of some ground points. */
data class Bounds(val minX: Double, val minZ: Double, val maxX: Double, val maxZ: Double) {
    val width: Double get() = maxX - minX
    val depth: Double get() = maxZ - minZ
}

/** A closed ring of ground points (FR-15's basics; the boundary tools arrive in Phase 4). */
class Polygon(val vertices: List<Vec2>) {
    /** The shoelace sum Σ(xᵢ·zᵢ₊₁ − xᵢ₊₁·zᵢ) / 2, positive in the D-07 orientation. */
    fun signedArea(): Double {
        var sum = 0.0
        for (i in vertices.indices) {
            val a = vertices[i]
            val b = vertices[(i + 1) % vertices.size]
            sum += a.x * b.z - b.x * a.z
        }
        return sum / 2
    }

    fun area(): Double = abs(signedArea())

    fun perimeter(): Double {
        var sum = 0.0
        for (i in vertices.indices) sum += vertices[i].distanceTo(vertices[(i + 1) % vertices.size])
        return sum
    }

    fun bounds(): Bounds =
        Bounds(vertices.minOf { it.x }, vertices.minOf { it.z }, vertices.maxOf { it.x }, vertices.maxOf { it.z })

    /** Even–odd ray cast; a point within [EDGE_EPS] of an edge counts as inside. */
    fun contains(p: Vec2): Boolean {
        var inside = false
        for (i in vertices.indices) {
            val a = vertices[i]
            val b = vertices[(i + 1) % vertices.size]
            if (distanceToSegment(p, a, b) <= EDGE_EPS) return true
            if ((a.z > p.z) != (b.z > p.z) && p.x < (b.x - a.x) * (p.z - a.z) / (b.z - a.z) + a.x) inside = !inside
        }
        return inside
    }

    private fun distanceToSegment(p: Vec2, a: Vec2, b: Vec2): Double {
        val ab = b - a
        val lengthSquared = ab.dot(ab)
        if (lengthSquared == 0.0) return p.distanceTo(a)
        val t = ((p - a).dot(ab) / lengthSquared).coerceIn(0.0, 1.0)
        return p.distanceTo(a + ab * t)
    }

    private companion object {
        const val EDGE_EPS = 1e-9
    }
}
