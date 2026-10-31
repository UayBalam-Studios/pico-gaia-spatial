package com.uaybalam.gaia.core.geom

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PolygonTest {
    private fun polygon(vararg points: Pair<Double, Double>) = Polygon(points.map { Vec2(it.first, it.second) })

    @Test
    fun `measures a rectangle`() {
        val square = polygon(0.0 to 0.0, 10.0 to 0.0, 10.0 to 10.0, 0.0 to 10.0)
        assertEquals(100.0, square.area(), EPS)
        assertEquals(40.0, square.perimeter(), EPS)
        assertEquals(Bounds(0.0, 0.0, 10.0, 10.0), square.bounds())
    }

    @Test
    fun `measures an L shape and tells inside from outside`() {
        val l = polygon(0.0 to 0.0, 20.0 to 0.0, 20.0 to 10.0, 10.0 to 10.0, 10.0 to 25.0, 0.0 to 25.0)
        assertEquals(350.0, l.area(), EPS)
        assertEquals(90.0, l.perimeter(), EPS)
        assertTrue(l.contains(Vec2(5.0, 20.0)))
        assertTrue(l.contains(Vec2(15.0, 5.0)))
        assertFalse(l.contains(Vec2(15.0, 20.0)))
    }

    @Test
    fun `a point on an edge counts as inside`() {
        val square = polygon(0.0 to 0.0, 10.0 to 0.0, 10.0 to 10.0, 0.0 to 10.0)
        assertTrue(square.contains(Vec2(10.0, 5.0)))
    }

    @Test
    fun `the signed area is positive in the plan's orientation`() {
        assertTrue(polygon(0.0 to 0.0, 10.0 to 0.0, 10.0 to 10.0, 0.0 to 10.0).signedArea() > 0)
    }

    private companion object {
        const val EPS = 1e-9
    }
}
