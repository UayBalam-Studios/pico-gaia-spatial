package com.uaybalam.gaia.core.geo

import com.uaybalam.gaia.core.config.ImportConfig
import com.uaybalam.gaia.core.geom.Vec2

/** FR-37's simplification, pure: Douglas–Peucker on a closed ring, the tolerance doubling until it fits. */
object Simplify {
    /** [ring] as is when it has at most [maxPoints]; otherwise simplified from [tolerance] meters up. */
    fun ring(ring: List<Vec2>, maxPoints: Int = ImportConfig.MAX_POINTS, tolerance: Double = ImportConfig.SIMPLIFY_TOLERANCE_M): List<Vec2> {
        if (ring.size <= maxPoints) return ring
        var tol = tolerance
        while (true) {
            val simplified = closed(ring, tol)
            if (simplified.size <= maxPoints) return simplified
            tol *= 2
        }
    }

    /** Split at point 0 and the point farthest from it; simplify each half; join them. */
    private fun closed(ring: List<Vec2>, tolerance: Double): List<Vec2> {
        val far = ring.indices.maxBy { ring[0].distanceTo(ring[it]) }
        val first = open(ring.subList(0, far + 1), tolerance)
        val second = open(ring.subList(far, ring.size) + ring[0], tolerance)
        return first.dropLast(1) + second.dropLast(1)
    }

    /** Douglas–Peucker on an open line: its ends always stay. */
    private fun open(line: List<Vec2>, tolerance: Double): List<Vec2> {
        if (line.size < 3) return line
        val a = line.first()
        val b = line.last()
        var worst = 0
        var worstDistance = 0.0
        for (i in 1 until line.size - 1) {
            val d = distanceToSegment(line[i], a, b)
            if (d > worstDistance) {
                worst = i
                worstDistance = d
            }
        }
        if (worstDistance <= tolerance) return listOf(a, b)
        return open(line.subList(0, worst + 1), tolerance).dropLast(1) + open(line.subList(worst, line.size), tolerance)
    }

    private fun distanceToSegment(p: Vec2, a: Vec2, b: Vec2): Double {
        val ab = b - a
        val lengthSquared = ab.dot(ab)
        if (lengthSquared == 0.0) return p.distanceTo(a)
        val t = ((p - a).dot(ab) / lengthSquared).coerceIn(0.0, 1.0)
        return p.distanceTo(a + ab * t)
    }
}
