package com.uaybalam.gaia.core.geom

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** The boundary tools of FR-15, on closed rings: the last vertex joins the first. */
object PolygonOps {
    /** No zero-length edge, no two non-adjacent edges touching, and no edge doubling back along the one before it. */
    fun isSimple(vertices: List<Vec2>): Boolean {
        val n = vertices.size
        if (n < MIN_RING) return false
        for (i in 0 until n) {
            val a = vertices[i]
            val b = vertices.edgeEnd(i)
            if (a.distanceTo(b) <= EPS) return false
            if (doublesBack(a, b, vertices.edgeEnd((i + 1) % n))) return false
            for (j in i + 2 until n) {
                if (i == 0 && j == n - 1) continue
                if (touch(a, b, vertices[j], vertices.edgeEnd(j))) return false
            }
        }
        return true
    }

    /** The ring in the D-07 orientation: reversed when its shoelace sum is negative. */
    fun normalize(vertices: List<Vec2>): List<Vec2> = if (Polygon(vertices).signedArea() < 0) vertices.reversed() else vertices

    /** Ear clipping: vertex indices, three per triangle, each with positive area in the D-07 convention. */
    fun triangulate(vertices: List<Vec2>): IntArray {
        if (vertices.size < MIN_RING) return IntArray(0)
        val ring = vertices.indices.toMutableList()
        if (Polygon(vertices).signedArea() < 0) ring.reverse()
        val triangles = ArrayList<Int>((vertices.size - 2) * MIN_RING)
        while (ring.size > MIN_RING) {
            val ear = ring.indices.firstOrNull { isEar(vertices, ring, it) } ?: break
            val size = ring.size
            val before = ring[(ear - 1 + size) % size]
            val after = ring[(ear + 1) % size]
            // A straight-through vertex covers no ground, so it's dropped without a triangle.
            if (turn(vertices[before], vertices[ring[ear]], vertices[after]) > EPS) {
                triangles += listOf(before, ring[ear], after)
            }
            ring.removeAt(ear)
        }
        if (ring.size == MIN_RING && turn(vertices[ring[0]], vertices[ring[1]], vertices[ring[2]]) > EPS) triangles += ring
        return triangles.toIntArray()
    }

    /** All four corners inside, and no footprint edge properly crossing a boundary edge (FR-15), which rules out notches. */
    fun rectInside(polygon: Polygon, obb: Obb): Boolean {
        val corners = obb.corners()
        if (!corners.all(polygon::contains)) return false
        val ring = polygon.vertices
        val reachX = obb.aabbWidth / 2
        val reachZ = obb.aabbDepth / 2
        for (j in ring.indices) {
            val c = ring[j]
            val d = ring.edgeEnd(j)
            // A side clear of the footprint's box can't cross it, and that's almost all of them.
            if (max(c.x, d.x) < obb.center.x - reachX || min(c.x, d.x) > obb.center.x + reachX) continue
            if (max(c.z, d.z) < obb.center.z - reachZ || min(c.z, d.z) > obb.center.z + reachZ) continue
            for (i in corners.indices) {
                if (properlyCross(corners[i], corners[(i + 1) % corners.size], c, d)) return false
            }
        }
        return true
    }

    /** Where two segments meet, or null when they don't. Collinear segments that overlap meet at an end of the overlap. */
    internal fun crossing(a: Vec2, b: Vec2, c: Vec2, d: Vec2): Vec2? {
        if (!touch(a, b, c, d)) return null
        val ab = b - a
        val cd = d - c
        val denominator = ab.x * cd.z - ab.z * cd.x
        if (abs(denominator) <= EPS) {
            return listOf(a, b, c, d).firstOrNull { isOn(it, a, b) && isOn(it, c, d) }
        }
        val t = ((c.x - a.x) * cd.z - (c.z - a.z) * cd.x) / denominator
        return a + ab * t.coerceIn(0.0, 1.0)
    }

    private fun isEar(vertices: List<Vec2>, ring: List<Int>, at: Int): Boolean {
        val size = ring.size
        val before = ring[(at - 1 + size) % size]
        val here = ring[at]
        val after = ring[(at + 1) % size]
        val a = vertices[before]
        val b = vertices[here]
        val c = vertices[after]
        val turning = turn(a, b, c)
        if (abs(turning) <= EPS) return true
        if (turning < 0) return false
        return ring.none { it != before && it != here && it != after && inTriangle(vertices[it], a, b, c) }
    }

    private fun inTriangle(p: Vec2, a: Vec2, b: Vec2, c: Vec2): Boolean =
        turn(a, b, p) >= -EPS && turn(b, c, p) >= -EPS && turn(c, a, p) >= -EPS

    private fun doublesBack(a: Vec2, b: Vec2, c: Vec2): Boolean = abs(turn(a, b, c)) <= EPS && (b - a).dot(c - b) < 0

    /** Positive when a → b → c bends the D-07 way. */
    private fun turn(a: Vec2, b: Vec2, c: Vec2): Double = (b.x - a.x) * (c.z - a.z) - (b.z - a.z) * (c.x - a.x)

    private fun properlyCross(a: Vec2, b: Vec2, c: Vec2, d: Vec2): Boolean =
        turn(c, d, a) * turn(c, d, b) < -EPS && turn(a, b, c) * turn(a, b, d) < -EPS

    private fun touch(a: Vec2, b: Vec2, c: Vec2, d: Vec2): Boolean =
        properlyCross(a, b, c, d) || isOn(a, c, d) || isOn(b, c, d) || isOn(c, a, b) || isOn(d, a, b)

    private fun isOn(p: Vec2, a: Vec2, b: Vec2): Boolean =
        abs(turn(a, b, p)) <= EPS &&
            p.x >= min(a.x, b.x) - EPS && p.x <= max(a.x, b.x) + EPS &&
            p.z >= min(a.z, b.z) - EPS && p.z <= max(a.z, b.z) + EPS

    private const val MIN_RING = 3
    private const val EPS = 1e-9
}
