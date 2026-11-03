package com.uaybalam.gaia.core.preview

import com.uaybalam.gaia.core.TestFixtures
import com.uaybalam.gaia.core.geom.Vec3
import com.uaybalam.gaia.core.plan.North
import com.uaybalam.gaia.core.plan.SiteFrame
import org.junit.Assert.assertEquals
import org.junit.Test

/** FR-43's camera references (α 52, ε 33 on the §6.8 plan). */
class PreviewCameraTest {
    private fun assertVec(expected: Vec3, actual: Vec3, eps: Double = 1e-4) {
        assertEquals(expected.x, actual.x, eps)
        assertEquals(expected.y, actual.y, eps)
        assertEquals(expected.z, actual.z, eps)
    }

    @Test
    fun `the default view's axes match the references`() {
        val basis = PreviewCamera.basis(52.0, 33.0)
        assertVec(Vec3(0.6157, 0.0, -0.7880), basis.r)
        assertVec(Vec3(-0.4292, 0.8387, -0.3353), basis.u)
        assertVec(Vec3(0.6609, 0.5446, 0.5163), basis.c)
        assertVec(Vec3(0.6157, -0.4292, 0.6609), basis.toView(Vec3(1.0, 0.0, 0.0)))
    }

    @Test
    fun `PreviewRoot's rotation takes site axes into view axes`() {
        val basis = PreviewCamera.basis(52.0, 33.0)
        val rotation = com.uaybalam.gaia.core.geom.Quat.fromRows(basis.r, basis.u, basis.c)
        assertVec(Vec3(0.6157, -0.4292, 0.6609), rotation.rotate(Vec3(1.0, 0.0, 0.0)))
        assertVec(basis.toView(Vec3(0.3, 1.2, -2.0)), rotation.rotate(Vec3(0.3, 1.2, -2.0)), 1e-9)
    }

    @Test
    fun `from straight ahead r is +X and u is +Y`() {
        val basis = PreviewCamera.basis(0.0, 0.0)
        assertVec(Vec3(1.0, 0.0, 0.0), basis.r, 1e-12)
        assertVec(Vec3(0.0, 1.0, 0.0), basis.u, 1e-12)
    }

    @Test
    fun `the elevation clamps to 12 and 78`() {
        assertEquals(12.0, PreviewCamera.clampElevation(5.0), 0.0)
        assertEquals(78.0, PreviewCamera.clampElevation(90.0), 0.0)
        assertEquals(78.0, PreviewCamera.dragged(52.0, 33.0, 0.0, 400.0).second, 0.0)
    }

    @Test
    fun `turning the view steps 45 degrees`() {
        assertEquals(97.0, PreviewCamera.turned(52.0, 1), 1e-9)
        assertEquals(7.0, PreviewCamera.turned(52.0, -1), 1e-9)
        assertEquals(322.0, PreviewCamera.turned(7.0, -1), 1e-9)
    }

    @Test
    fun `the compass and its pinch on the mockup plan`() {
        val plan = TestFixtures.mockupPlan
        val psi0 = SiteFrame.psi0(plan.plot)
        val north = SiteFrame.toSite(North.direction(plan.plot.northBearingDeg!!), psi0)
        assertEquals(-113.08, PreviewCamera.compassDeg(north, PreviewCamera.basis(52.0, 33.0)), 0.01)
        assertEquals(180.04, PreviewCamera.northUpAzimuth(north), 0.01)
    }
}
