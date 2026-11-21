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
        // From the headset: a quick press that turned the controller 7.6° is a tap; the 733 ms, 10.2° one was a drag.
        assertTrue(RayTap.isTap(99, 7.6))
        assertFalse(RayTap.isTap(733, 10.2))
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

    @Test
    fun `the ray from the headset's drag lands where its hit did`() {
        // From the headset's drag: the controller at (0.124, 1.065, −0.182) pointing (−0.045, −0.507, −0.861); its hit (0.029, 0, −1.992).
        val at = RayTap.groundFromRay(Vec3(0.124, 1.065, -0.182), Vec3(-0.045, -0.507, -0.861), 0.0)!!
        assertEquals(0.029, at.x, 0.01)
        assertEquals(-1.992, at.z, 0.01)
    }

    @Test
    fun `a ray that doesn't come down, or a controller that isn't in a hand, gives no ground point`() {
        assertNull(RayTap.groundFromRay(Vec3(0.0, 1.0, 0.0), Vec3(0.0, 0.2, -1.0), 0.0))
        assertNull(RayTap.groundFromRay(Vec3(0.0, 1.0, 0.0), Vec3(0.0, -0.01, -1.0), 0.0))
        // View pixels instead of meters: far below the ground.
        assertNull(RayTap.groundFromRay(Vec3(1589.7, -1943.4, -454.4), Vec3(0.0, -1.0, 0.0), 0.0))
        assertNull(RayTap.groundFromRay(Vec3(0.0, 5.0, 0.0), Vec3(0.0, -1.0, -1.0), 0.0))
    }

    @Test
    fun `a ray landing past the place limit is ignored`() {
        // 1 m up, dropping 1 in 20: it would land 20 m away.
        assertNull(RayTap.groundFromRay(Vec3(0.0, 1.0, 0.0), Vec3(0.0, -0.05, -1.0), 0.0))
    }

    private companion object {
        const val EPS = 1e-9
    }
}
