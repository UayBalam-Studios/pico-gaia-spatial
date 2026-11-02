package com.uaybalam.gaia.core.sun

import com.uaybalam.gaia.core.geom.Vec3
import org.junit.Assert.assertEquals
import org.junit.Test

class SunDirectionTest {
    private fun assertVec(x: Double, y: Double, z: Double, actual: Vec3) {
        assertEquals(x, actual.x, EPS)
        assertEquals(y, actual.y, EPS)
        assertEquals(z, actual.z, EPS)
    }

    @Test
    fun `matches FR-27's plan references`() {
        assertVec(0.0, 0.7071, 0.7071, SunDirection.inPlan(SunAngles(180.0, 45.0), 0.0))
        assertVec(0.0, 0.0, -1.0, SunDirection.inPlan(SunAngles(90.0, 0.0), 90.0))
    }

    @Test
    fun `turns by the alignment in the Stage`() {
        assertVec(-0.7071, 0.7071, 0.0, SunDirection.inStage(Vec3(0.0, 0.7071, 0.7071), 90.0))
    }

    private companion object {
        const val EPS = 1e-4
    }
}
