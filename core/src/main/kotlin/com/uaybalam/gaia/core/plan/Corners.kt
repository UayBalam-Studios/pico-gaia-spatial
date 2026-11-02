package com.uaybalam.gaia.core.plan

import com.uaybalam.gaia.core.config.AlignConfig
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.geom.edgeLength

/** Two of a boundary's corners, by index: the ones to pinch first and second. */
data class CornerPair(val i: Int, val j: Int)

/** Naming and picking a boundary's corners (FR-06, FR-16). */
object Corners {
    /** The UI's name for corner [index]: A, B … Z, then AA, AB … (the limit of 64 corners needs two letters). */
    fun letter(index: Int): String {
        val first = index / LETTERS
        val last = LETTER_A + index % LETTERS
        return if (first == 0) last.toString() else "${LETTER_A + first - 1}$last"
    }

    /** FR-06's default: the corners of the longest edge within marker range (ties go to the lower index), or edge 0's. */
    fun defaultPair(vertices: List<Vec2>): CornerPair {
        var best = -1
        for (i in vertices.indices) {
            val length = vertices.edgeLength(i)
            if (length < AlignConfig.MARKER_MIN_SEP_M || length > AlignConfig.MARKER_MAX_SEP_M) continue
            if (best < 0 || length > vertices.edgeLength(best) + TIE_EPS) best = i
        }
        val edge = if (best < 0) 0 else best
        return CornerPair(edge, (edge + 1) % vertices.size)
    }

    /** The corner list's rule: two different corners at least `MARKER_MIN_SEP_M` apart (UI-18). */
    fun canPair(vertices: List<Vec2>, i: Int, j: Int): Boolean =
        i != j && i in vertices.indices && j in vertices.indices && vertices[i].distanceTo(vertices[j]) >= AlignConfig.MARKER_MIN_SEP_M

    /** The pair to use once corner [i] is chosen: [preferred] when it still works, else the next corner, else the farthest. */
    fun pairWith(vertices: List<Vec2>, i: Int, preferred: Int): CornerPair {
        if (canPair(vertices, i, preferred)) return CornerPair(i, preferred)
        val next = (i + 1) % vertices.size
        if (canPair(vertices, i, next)) return CornerPair(i, next)
        return CornerPair(i, vertices.indices.maxByOrNull { vertices[i].distanceTo(vertices[it]) } ?: next)
    }

    /** The edge joining two adjacent corners, or null when they aren't adjacent (FR-18). */
    fun edgeBetween(i: Int, j: Int, count: Int): Int? =
        when {
            (i + 1) % count == j -> i
            (j + 1) % count == i -> j
            else -> null
        }

    private const val LETTERS = 26
    private const val LETTER_A = 'A'
    private const val TIE_EPS = 1e-9
}
