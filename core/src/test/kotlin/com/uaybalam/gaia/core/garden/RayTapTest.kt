package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.geom.Quat
import com.uaybalam.gaia.core.geom.Vec3
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RayTapTest {
    @Test
    fun `a quick, steady press is a tap`() {
        assertTrue(RayTap.isTap(100, 1.0))
        assertFalse(RayTap.isTap(900, 1.0))
        assertFalse(RayTap.isTap(100, 12.0))
        assertFalse(RayTap.isTap(-1, 0.0))
    }

    @Test
    fun `the turn between two orientations ignores the quaternion's sign`() {
        val a = Quat.aboutY(0.0)
        val b = Quat.aboutY(Math.toRadians(30.0))
        assertEquals(30.0, RayTap.turnDeg(a, b), EPS)
        assertEquals(30.0, RayTap.turnDeg(a, Quat(-b.x, -b.y, -b.z, -b.w)), EPS)
        assertEquals(0.0, RayTap.turnDeg(b, b), EPS)
    }

    @Test
    fun `the headset's press 2 m ahead lands where the system hit the ground`() {
        // From the headset's log: the ray's hit at (0.029, 0.000, −1.992).
        val at = RayTap.groundPoint(Vec3(0.029, 0.0, -1.992), 0.0)!!
        assertEquals(0.029, at.x, EPS)
        assertEquals(-1.992, at.z, EPS)
    }

    @Test
    fun `the ground's height counts`() {
        assertEquals(-2.0, RayTap.groundPoint(Vec3(0.0, 0.22, -2.0), 0.2)!!.z, EPS)
        assertNull(RayTap.groundPoint(Vec3(0.0, 0.0, -2.0), 0.2))
    }

    @Test
    fun `a hit off the ground, like a press on the dock, is no ground tap`() {
        // The dock sits 0.45 m below the eye, about 1.15 m up.
        assertNull(RayTap.groundPoint(Vec3(-0.49, 1.15, -0.49), 0.0))
    }

    private companion object {
        const val EPS = 1e-9
    }
}
