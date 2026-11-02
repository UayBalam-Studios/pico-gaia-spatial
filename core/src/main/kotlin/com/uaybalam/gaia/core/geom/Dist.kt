package com.uaybalam.gaia.core.geom

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** A distance and the closest point on each shape, in the order they were passed. */
data class Closest(val distance: Double, val a: Vec2, val b: Vec2)

/**
 * Distances on the ground (FR-15), each with its closest points. When the closest features are parallel edges whose
 * projections overlap, the closest points are the midpoints of the overlapping interval, so a clearance line sits in the
 * middle of the shared stretch.
 */
object Dist {
    fun pointSegment(p: Vec2, a: Vec2, b: Vec2): Closest {
        val ab = b - a
        val lengthSquared = ab.dot(ab)
        val t = if (lengthSquared == 0.0) 0.0 else ((p - a).dot(ab) / lengthSquared).coerceIn(0.0, 1.0)
        val q = a + ab * t
        return Closest(p.distanceTo(q), p, q)
    }

    /** 0 when they intersect. */
    fun obbSegment(obb: Obb, a: Vec2, b: Vec2): Closest {
        if (obb.contains(a)) return Closest(0.0, a, a)
        if (obb.contains(b)) return Closest(0.0, b, b)
        val edges = edgesOf(obb)
        for (edge in edges) {
            PolygonOps.crossing(edge.a, edge.b, a, b)?.let { return Closest(0.0, it, it) }
        }
        return closestBetween(edges, listOf(Segment(a, b)))
    }

    /** 0 when the SAT penetration is above 0; otherwise the smallest vertex-to-edge distance both ways. */
    fun obbObb(a: Obb, b: Obb): Closest {
        if (a.penetration(b) > 0.0) {
            val middle = (a.center + b.center) * HALF
            return Closest(0.0, middle, middle)
        }
        return closestBetween(edgesOf(a), edgesOf(b))
    }

    private class Segment(val a: Vec2, val b: Vec2)

    private fun edgesOf(obb: Obb): List<Segment> {
        val corners = obb.corners()
        return corners.indices.map { Segment(corners[it], corners[(it + 1) % corners.size]) }
    }

    private fun closestBetween(first: List<Segment>, second: List<Segment>): Closest {
        var best = Closest(Double.MAX_VALUE, Vec2.ZERO, Vec2.ZERO)
        for (edge in first) {
            for (p in listOf(edge.a, edge.b)) {
                for (other in second) {
                    val found = pointSegment(p, other.a, other.b)
                    if (found.distance < best.distance) best = found
                }
            }
        }
        for (other in second) {
            for (p in listOf(other.a, other.b)) {
                for (edge in first) {
                    val found = pointSegment(p, edge.a, edge.b)
                    if (found.distance < best.distance) best = Closest(found.distance, found.b, p)
                }
            }
        }
        return midpointsOfParallels(first, second, best)
    }

    private fun midpointsOfParallels(first: List<Segment>, second: List<Segment>, best: Closest): Closest {
        for (edge in first) {
            val length = edge.a.distanceTo(edge.b)
            if (length == 0.0) continue
            val along = (edge.b - edge.a) * (1 / length)
            for (other in second) {
                val otherLength = other.a.distanceTo(other.b)
                if (otherLength == 0.0) continue
                val otherAlong = (other.b - other.a) * (1 / otherLength)
                if (abs(along.x * otherAlong.z - along.z * otherAlong.x) > PARALLEL_EPS) continue
                val s0 = (other.a - edge.a).dot(along)
                val s1 = (other.b - edge.a).dot(along)
                val from = max(0.0, min(s0, s1))
                val to = min(length, max(s0, s1))
                if (to - from <= DISTANCE_EPS) continue
                val middle = edge.a + along * ((from + to) * HALF)
                val across = pointSegment(middle, other.a, other.b)
                if (abs(across.distance - best.distance) <= DISTANCE_EPS) return Closest(best.distance, middle, across.b)
            }
        }
        return best
    }

    private const val HALF = 0.5
    private const val PARALLEL_EPS = 1e-9
    private const val DISTANCE_EPS = 1e-9
}
