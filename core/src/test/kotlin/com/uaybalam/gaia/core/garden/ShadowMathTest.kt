package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.geom.Obb
import com.uaybalam.gaia.core.geom.Polygon
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.geom.Vec3
import com.uaybalam.gaia.core.sun.SunAngles
import com.uaybalam.gaia.core.sun.SunDirection
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShadowMathTest {
    private val box = ShadowMath.boxHull(1.0, 2.0, 1.0)
    private val footprint = Obb(Vec2.ZERO, 0.5, 0.5, 0.0)

    @Test
    fun `a box's shadow matches FR-28's reference`() {
        val north = 30.0
        val sun = SunDirection.inPlan(SunAngles(north + 90.0, 45.0), north)
        val shadow = ShadowMath.polygon(ShadowCaster(box, 0.0, footprint), sun)
        val bounds = Polygon(shadow).bounds()
        assertEquals(-2.50, bounds.minX, EPS)
        assertEquals(0.50, bounds.maxX, EPS)
        assertEquals(-0.50, bounds.minZ, EPS)
        assertEquals(0.50, bounds.maxZ, EPS)
        assertEquals(3.00, Polygon(shadow).area(), EPS)
        assertTrue(Polygon(shadow).signedArea() > 0)
    }

    @Test
    fun `a low sun throws no shadow`() {
        assertFalse(ShadowMath.shows(2.0))
        assertFalse(ShadowMath.shows(3.0))
        assertTrue(ShadowMath.shows(3.01))
    }

    @Test
    fun `a long shadow stops at 40 m`() {
        val sun = SunDirection.inPlan(SunAngles(90.0, 5.0), 0.0)
        val tiny = Obb(Vec2.ZERO, 0.001, 0.001, 0.0)
        val shadow = ShadowMath.polygon(ShadowCaster(listOf(Vec3(0.0, 4.0, 0.0)), 0.0, tiny), sun)
        assertEquals(40.0, shadow.maxOf { it.length() }, EPS)
    }

    @Test
    fun `an item on a surface throws from its real height`() {
        val sun = SunDirection.inPlan(SunAngles(90.0, 45.0), 0.0)
        val shadow = ShadowMath.polygon(ShadowCaster(box, 0.30, footprint), sun)
        assertEquals(-2.80, Polygon(shadow).bounds().minX, EPS)
    }

    @Test
    fun `a yaw-90 item's shadow is the yaw-0 shadow turned by 90 degrees, under a sun turned with it`() {
        val hull = listOf(Vec3(1.0, 1.0, 0.0), Vec3(-0.5, 1.5, 0.2), Vec3(0.2, 0.5, -0.8), Vec3(-0.3, 2.0, -0.1))
        val sun = SunDirection.inPlan(SunAngles(50.0, 35.0), 0.0)
        val turnedSun = SunDirection.inStage(sun, 90.0)
        val at = Vec2(3.0, -2.0)
        val yaw0 = ShadowMath.polygon(ShadowCaster(hull, 0.0, Obb(at, 0.6, 0.3, 0.0)), sun)
        val yaw90 = ShadowMath.polygon(ShadowCaster(hull, 0.0, Obb(at, 0.6, 0.3, 90.0)), turnedSun)
        val expected = yaw0.map { at + turned90(it - at) }
        assertEquals(expected.size, yaw90.size)
        for (p in yaw90) assertTrue("$p", expected.any { abs(it.x - p.x) < EPS && abs(it.z - p.z) < EPS })
    }

    private fun turned90(p: Vec2) = Vec2(-p.z, p.x)

    private companion object {
        const val EPS = 1e-6
    }
}
