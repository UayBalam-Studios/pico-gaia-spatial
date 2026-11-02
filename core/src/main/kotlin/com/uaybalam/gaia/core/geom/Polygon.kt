package com.uaybalam.gaia.core.geom

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** The bounding box of some ground points. */
data class Bounds(val minX: Double, val minZ: Double, val maxX: Double, val maxZ: Double) {
    val width: Double get() = maxX - minX
    val depth: Double get() = maxZ - minZ
}

/** Where edge [i] of a closed ring ends: edge i runs from vertex i to vertex i + 1, wrapping (FR-16). */
fun List<Vec2>.edgeEnd(i: Int): Vec2 = this[(i + 1) % size]

/** The length of edge [i] of a closed ring. */
fun List<Vec2>.edgeLength(i: Int): Double = this[i].distanceTo(edgeEnd(i))

/** A closed ring of ground points (FR-15's measures; `PolygonOps` has the boundary tools). */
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

    /** The area centroid, or the mean of the vertices for a ring with no area. */
    fun centroid(): Vec2 {
        val signed = signedArea()
        if (signed == 0.0) return vertices.fold(Vec2.ZERO, Vec2::plus) * (1.0 / vertices.size)
        var x = 0.0
        var z = 0.0
        for (i in vertices.indices) {
            val a = vertices[i]
            val b = vertices.edgeEnd(i)
            val cross = a.x * b.z - b.x * a.z
            x += (a.x + b.x) * cross
            z += (a.z + b.z) * cross
        }
        return Vec2(x, z) * (1 / (CENTROID_FACTOR * signed))
    }

    /** Even–odd ray cast; a point within [EDGE_EPS] of an edge counts as inside. */
    fun contains(p: Vec2): Boolean {
        var inside = false
        for (i in vertices.indices) {
            val a = vertices[i]
            val b = vertices[(i + 1) % vertices.size]
            if (nearBoxOf(p, a, b) && distanceToSegment(p, a, b) <= EDGE_EPS) return true
            if ((a.z > p.z) != (b.z > p.z) && p.x < (b.x - a.x) * (p.z - a.z) / (b.z - a.z) + a.x) inside = !inside
        }
        return inside
    }

    /** Whether [p] is within [EDGE_EPS] of the box around a → b, which almost no edge is: the rules ask this for every item corner. */
    private fun nearBoxOf(p: Vec2, a: Vec2, b: Vec2): Boolean =
        p.x >= min(a.x, b.x) - EDGE_EPS && p.x <= max(a.x, b.x) + EDGE_EPS &&
            p.z >= min(a.z, b.z) - EDGE_EPS && p.z <= max(a.z, b.z) + EDGE_EPS

    private fun distanceToSegment(p: Vec2, a: Vec2, b: Vec2): Double {
        val ab = b - a
        val lengthSquared = ab.dot(ab)
        if (lengthSquared == 0.0) return p.distanceTo(a)
        val t = ((p - a).dot(ab) / lengthSquared).coerceIn(0.0, 1.0)
        return p.distanceTo(a + ab * t)
    }

    private companion object {
        const val EDGE_EPS = 1e-9
        const val CENTROID_FACTOR = 6.0
    }
}
