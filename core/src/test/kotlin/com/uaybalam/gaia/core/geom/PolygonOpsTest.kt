package com.uaybalam.gaia.core.geom

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PolygonOpsTest {
    private fun ring(vararg points: Pair<Double, Double>) = points.map { Vec2(it.first, it.second) }

    private val square = ring(0.0 to 0.0, 10.0 to 0.0, 10.0 to 10.0, 0.0 to 10.0)
    private val lShape = ring(0.0 to 0.0, 20.0 to 0.0, 20.0 to 10.0, 10.0 to 10.0, 10.0 to 25.0, 0.0 to 25.0)
    private val uShape =
        ring(0.0 to 0.0, 30.0 to 0.0, 30.0 to 20.0, 20.0 to 20.0, 20.0 to 10.0, 10.0 to 10.0, 10.0 to 20.0, 0.0 to 20.0)

    @Test
    fun `the FR-15 rings measure as written`() {
        assertEquals(100.0, Polygon(square).area(), EPS)
        assertEquals(40.0, Polygon(square).perimeter(), EPS)
        assertEquals(350.0, Polygon(lShape).area(), EPS)
        assertEquals(90.0, Polygon(lShape).perimeter(), EPS)
        assertTrue(Polygon(lShape).contains(Vec2(5.0, 20.0)))
        assertTrue(Polygon(lShape).contains(Vec2(15.0, 5.0)))
        assertFalse(Polygon(lShape).contains(Vec2(15.0, 20.0)))
        assertEquals(500.0, Polygon(uShape).area(), EPS)
    }

    @Test
    fun `a footprint across a notch isn't inside though its corners are`() {
        val across = Obb(Vec2(15.0, 16.5), 10.0, 1.5, 0.0)
        assertTrue(across.corners().all(Polygon(uShape)::contains))
        assertFalse(PolygonOps.rectInside(Polygon(uShape), across))
    }

    @Test
    fun `a footprint is inside only when all of it is`() {
        val polygon = Polygon(square)
        assertTrue(PolygonOps.rectInside(polygon, Obb(Vec2(5.0, 5.0), 1.0, 1.0, 30.0)))
        assertFalse(PolygonOps.rectInside(polygon, Obb(Vec2(9.5, 5.0), 1.0, 1.0, 0.0)))
    }

    @Test
    fun `a bow-tie isn't simple and the plain rings are`() {
        assertFalse(PolygonOps.isSimple(ring(0.0 to 0.0, 10.0 to 10.0, 10.0 to 0.0, 0.0 to 10.0)))
        assertTrue(PolygonOps.isSimple(square))
        assertTrue(PolygonOps.isSimple(lShape))
        assertTrue(PolygonOps.isSimple(uShape))
    }

    @Test
    fun `a zero-length edge or a line doubling back isn't simple`() {
        assertFalse(PolygonOps.isSimple(ring(0.0 to 0.0, 0.0 to 0.0, 10.0 to 0.0, 10.0 to 10.0)))
        assertFalse(PolygonOps.isSimple(ring(0.0 to 0.0, 10.0 to 0.0, 5.0 to 0.0)))
    }

    @Test
    fun `normalize reverses a clockwise-listed rectangle`() {
        val reversed = square.reversed()
        assertTrue(Polygon(reversed).signedArea() < 0)
        assertEquals(square, PolygonOps.normalize(reversed))
        assertEquals(square, PolygonOps.normalize(square))
    }

    @Test
    fun `triangles cover the ring with positive area`() {
        for (shape in listOf(square, lShape, uShape, uShape.reversed())) {
            val triangles = PolygonOps.triangulate(shape)
            assertEquals((shape.size - 2) * 3, triangles.size)
            var total = 0.0
            for (t in triangles.indices step 3) {
                val area = Polygon(listOf(shape[triangles[t]], shape[triangles[t + 1]], shape[triangles[t + 2]])).signedArea()
                assertTrue(area > 0)
                total += area
            }
            assertEquals(Polygon(shape).area(), total, EPS)
        }
    }

    @Test
    fun `a straight-through vertex makes no triangle`() {
        val triangles = PolygonOps.triangulate(ring(0.0 to 0.0, 5.0 to 0.0, 10.0 to 0.0, 10.0 to 10.0, 0.0 to 10.0))
        var total = 0.0
        for (t in triangles.indices step 3) {
            val points = listOf(triangles[t], triangles[t + 1], triangles[t + 2])
            total += Polygon(points.map { ring(0.0 to 0.0, 5.0 to 0.0, 10.0 to 0.0, 10.0 to 10.0, 0.0 to 10.0)[it] }).signedArea()
        }
        assertEquals(100.0, total, EPS)
    }

    @Test
    fun `too few vertices make no triangles`() {
        assertArrayEquals(IntArray(0), PolygonOps.triangulate(ring(0.0 to 0.0, 1.0 to 0.0)))
    }

    @Test
    fun `the centroid of a rectangle is its middle and an L sits toward its mass`() {
        assertEquals(Vec2(5.0, 5.0), Polygon(square).centroid())
        val c = Polygon(lShape).centroid()
        // A 20 × 10 box at (10, 5) and a 10 × 15 box at (5, 17.5).
        assertEquals((200 * 10.0 + 150 * 5.0) / 350, c.x, EPS)
        assertEquals((200 * 5.0 + 150 * 17.5) / 350, c.z, EPS)
    }

    private companion object {
        const val EPS = 1e-9
    }
}
