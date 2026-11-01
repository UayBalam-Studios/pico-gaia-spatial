package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.geom.Vec2
import org.junit.Assert.assertEquals
import org.junit.Test

class AnchorNamingTest {
    @Test
    fun `names carry the plan and the marker`() {
        assertEquals("gaia:p_x:A", AnchorNaming.name("p_x", MarkerId.A))
        assertEquals("gaia:p_x:B", AnchorNaming.name("p_x", MarkerId.B))
    }

    @Test
    fun `A to B along +Z is -90 degrees about +Y, with local +X along +Z`() {
        val yaw = AnchorNaming.yawDeg(Vec2.ZERO, Vec2(0.0, 6.0))
        assertEquals(-90.0, yaw, EPS)
        val axis = AnchorNaming.axisOf(yaw)
        assertEquals(0.0, axis.x, EPS)
        assertEquals(1.0, axis.z, EPS)
    }

    @Test
    fun `A to B along +X needs no turn`() {
        assertEquals(0.0, AnchorNaming.yawDeg(Vec2(1.0, 1.0), Vec2(7.0, 1.0)), EPS)
        assertEquals(1.0, AnchorNaming.axisOf(0.0).x, EPS)
    }

    @Test
    fun `the axis points at B whichever way the markers lie`() {
        val a = Vec2(1.5, 1.134)
        val b = Vec2(6.696, 4.134)
        val axis = AnchorNaming.axisOf(AnchorNaming.yawDeg(a, b))
        val along = (b - a) * (1.0 / a.distanceTo(b))
        assertEquals(along.x, axis.x, EPS)
        assertEquals(along.z, axis.z, EPS)
    }

    private companion object {
        const val EPS = 1e-9
    }
}
