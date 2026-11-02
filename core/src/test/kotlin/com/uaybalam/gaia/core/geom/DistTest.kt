package com.uaybalam.gaia.core.geom

import org.junit.Assert.assertEquals
import org.junit.Test

class DistTest {
    private fun assertPoint(x: Double, z: Double, p: Vec2) {
        assertEquals(x, p.x, EPS)
        assertEquals(z, p.z, EPS)
    }

    @Test
    fun `a point to a segment, inside and past its ends`() {
        val middle = Dist.pointSegment(Vec2(5.0, 3.0), Vec2.ZERO, Vec2(10.0, 0.0))
        assertEquals(3.0, middle.distance, EPS)
        assertPoint(5.0, 0.0, middle.b)
        val past = Dist.pointSegment(Vec2(13.0, 4.0), Vec2.ZERO, Vec2(10.0, 0.0))
        assertEquals(5.0, past.distance, EPS)
        assertPoint(10.0, 0.0, past.b)
    }

    @Test
    fun `two boxes side by side meet at the middle of their shared stretch`() {
        val found = Dist.obbObb(Obb(Vec2.ZERO, 0.5, 0.5, 0.0), Obb(Vec2(3.0, 0.0), 0.5, 0.5, 0.0))
        assertEquals(2.0, found.distance, EPS)
        assertPoint(0.5, 0.0, found.a)
        assertPoint(2.5, 0.0, found.b)
    }

    @Test
    fun `a partly shared stretch uses the overlap's midpoint`() {
        val found = Dist.obbObb(Obb(Vec2.ZERO, 0.5, 1.0, 0.0), Obb(Vec2(3.0, 1.5), 0.5, 1.0, 0.0))
        assertEquals(2.0, found.distance, EPS)
        assertPoint(0.5, 0.75, found.a)
        assertPoint(2.5, 0.75, found.b)
    }

    @Test
    fun `a turned box reaches a segment with its corner`() {
        val found = Dist.obbSegment(Obb(Vec2.ZERO, 0.5, 0.5, 45.0), Vec2(-5.0, 2.0), Vec2(5.0, 2.0))
        assertEquals(1.2929, found.distance, ROUGH)
        assertPoint(0.0, 2.0, found.b)
    }

    @Test
    fun `a box and a parallel side meet at the middle of the box's edge`() {
        val found = Dist.obbSegment(Obb(Vec2.ZERO, 0.95, 0.55, 0.0), Vec2(5.0, -5.0), Vec2(5.0, 5.0))
        assertEquals(4.05, found.distance, EPS)
        assertPoint(0.95, 0.0, found.a)
        assertPoint(5.0, 0.0, found.b)
    }

    @Test
    fun `a segment through a box or ending inside it is at 0`() {
        val box = Obb(Vec2.ZERO, 1.0, 1.0, 0.0)
        assertEquals(0.0, Dist.obbSegment(box, Vec2(-5.0, 0.0), Vec2(5.0, 0.0)).distance, EPS)
        assertEquals(0.0, Dist.obbSegment(box, Vec2(0.0, 0.0), Vec2(5.0, 0.0)).distance, EPS)
    }

    @Test
    fun `overlapping boxes are at 0`() {
        assertEquals(0.0, Dist.obbObb(Obb(Vec2.ZERO, 1.0, 1.0, 0.0), Obb(Vec2(1.5, 0.0), 1.0, 1.0, 20.0)).distance, EPS)
    }

    private companion object {
        const val EPS = 1e-9
        const val ROUGH = 1e-4
    }
}
