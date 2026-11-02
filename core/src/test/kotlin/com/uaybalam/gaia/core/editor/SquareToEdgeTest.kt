package com.uaybalam.gaia.core.editor

import com.uaybalam.gaia.core.geom.Vec2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SquareToEdgeTest {
    private val square = listOf(Vec2(-5.0, -5.0), Vec2(5.0, -5.0), Vec2(5.0, 5.0), Vec2(-5.0, 5.0))

    /** A ring whose nearest edge to (5, 0) runs from (0, 0) to (10, 1), at 5.71°. */
    private val sloped = listOf(Vec2(0.0, 0.0), Vec2(10.0, 1.0), Vec2(10.0, 20.0), Vec2(0.0, 20.0))

    @Test
    fun `it turns to whichever quarter of the edge is closest`() {
        assertEquals(5.71, SquareToEdge.yaw(Vec2(5.0, 1.0), 12.0, sloped)!!, 0.01)
        assertEquals(95.71, SquareToEdge.yaw(Vec2(5.0, 1.0), 80.0, sloped)!!, 0.01)
    }

    @Test
    fun `four equally near edges go to the lowest index`() {
        // Edge 0 is at 0°, and edge 1 at 90° would give the same set of yaws, so a tilted ring tells them apart.
        val kite = listOf(Vec2(0.0, -5.0), Vec2(5.0, 0.0), Vec2(0.0, 5.0), Vec2(-5.0, 0.0))
        assertEquals(45.0, SquareToEdge.yaw(Vec2.ZERO, 50.0, kite)!!, EPS)
        assertEquals(0.0, SquareToEdge.yaw(Vec2.ZERO, 10.0, square)!!, EPS)
    }

    @Test
    fun `a tie between two yaws goes to the smaller`() {
        assertEquals(0.0, SquareToEdge.yaw(Vec2.ZERO, 45.0, square)!!, EPS)
    }

    @Test
    fun `the nearest side decides`() {
        // The shed in the PRD's check: at (0, -3), the nearest side is z = −5.
        assertEquals(0.0, SquareToEdge.yaw(Vec2(0.0, -3.0), 12.0, square)!!, EPS)
    }

    @Test
    fun `without a boundary there's no answer`() {
        assertNull(SquareToEdge.yaw(Vec2.ZERO, 12.0, emptyList()))
    }

    private companion object {
        const val EPS = 1e-9
    }
}
