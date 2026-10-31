package com.uaybalam.gaia.core.geom

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ObbTest {
    private fun box(x: Double, z: Double, w: Double = 1.0, d: Double = 1.0, yaw: Double = 0.0) =
        Obb(Vec2(x, z), w / 2, d / 2, yaw)

    @Test
    fun `measures the overlap of two boxes`() {
        assertEquals(0.005, box(0.0, 0.0).penetration(box(0.995, 0.0)), EPS)
        assertEquals(0.02, box(0.0, 0.0).penetration(box(0.98, 0.0)), EPS)
    }

    @Test
    fun `measures a rotated box against an upright one`() {
        val big = box(0.0, 0.0, 2.0, 2.0)
        assertEquals(0.107, big.penetration(box(1.6, 0.0, yaw = 45.0)), 0.001)
        assertEquals(0.0, big.penetration(box(1.75, 0.0, yaw = 45.0)), EPS)
    }

    @Test
    fun `boxes apart don't overlap`() {
        assertEquals(0.0, box(0.0, 0.0).penetration(box(3.0, 0.0)), EPS)
    }

    @Test
    fun `corners follow the yaw`() {
        val corners = box(0.0, 0.0, 1.9, 1.1, 90.0).corners()
        for (corner in corners) {
            assertEquals(0.55, kotlin.math.abs(corner.x), EPS)
            assertEquals(0.95, kotlin.math.abs(corner.z), EPS)
        }
        assertEquals(4, corners.toSet().size)
    }

    @Test
    fun `the bounding box turns with the yaw`() {
        val quarter = box(0.0, 0.0, 1.9, 1.1, 90.0)
        assertEquals(1.1, quarter.aabbWidth, EPS)
        assertEquals(1.9, quarter.aabbDepth, EPS)
    }

    @Test
    fun `contains points in its rotated frame`() {
        val quarter = box(0.0, 0.0, 1.9, 1.1, 90.0)
        assertTrue(quarter.contains(Vec2(0.5, 0.9)))
        assertFalse(quarter.contains(Vec2(0.9, 0.5)))
    }

    private companion object {
        const val EPS = 1e-9
    }
}
