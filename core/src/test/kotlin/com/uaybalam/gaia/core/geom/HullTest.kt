package com.uaybalam.gaia.core.geom

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HullTest {
    @Test
    fun `a grid of points gives its 4 corners in positive orientation`() {
        val grid = (0..2).flatMap { x -> (0..2).map { z -> Vec2(x.toDouble(), z.toDouble()) } }
        val hull = Hull.of(grid)
        assertEquals(setOf(Vec2(0.0, 0.0), Vec2(2.0, 0.0), Vec2(2.0, 2.0), Vec2(0.0, 2.0)), hull.toSet())
        assertEquals(4, hull.size)
        assertTrue(Polygon(hull).signedArea() > 0)
    }

    @Test
    fun `collinear points are dropped`() {
        val hull = Hull.of(listOf(Vec2(0.0, 0.0), Vec2(1.0, 0.0), Vec2(2.0, 0.0), Vec2(1.0, 1.0)))
        assertEquals(3, hull.size)
        assertTrue(Vec2(1.0, 0.0) !in hull)
    }

    @Test
    fun `two points or a line have no area`() {
        assertTrue(Hull.of(listOf(Vec2(0.0, 0.0), Vec2(1.0, 0.0))).size < 3)
        assertTrue(Hull.of(listOf(Vec2(0.0, 0.0), Vec2(1.0, 1.0), Vec2(2.0, 2.0))).size < 3)
        assertTrue(Hull.of(listOf(Vec2(1.0, 1.0), Vec2(1.0, 1.0))).size < 3)
        assertTrue(Hull.of(emptyList()).isEmpty())
    }
}
