package com.uaybalam.gaia.core.preview

import com.uaybalam.gaia.core.TestFixtures
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.geom.Vec3
import com.uaybalam.gaia.core.plan.MapView
import com.uaybalam.gaia.core.plan.SiteFrame
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Test

/** FR-43's hit path: plan → view → plan, and PlanFrame's turn. */
class PreviewHitTest {
    private val plan = TestFixtures.mockupPlan

    @Test
    fun `plan to view and back round trips for seeded views`() {
        val random = Random(SEED)
        repeat(VIEWS) {
            val view =
                MapView(
                    zoomLevel = random.nextInt(0, 5),
                    centerX = random.nextDouble(-5.0, 20.0),
                    centerZ = random.nextDouble(-5.0, 25.0),
                    azimuthDeg = random.nextDouble(0.0, 360.0),
                    elevationDeg = random.nextDouble(12.0, 78.0),
                )
            val t = PreviewHit.transform(plan, TestFixtures.catalog, view, 728.0, 584.0, 1250.0, 0.20)
            val p = Vec2(random.nextDouble(-2.0, 15.0), random.nextDouble(0.0, 21.0))
            val back = t.viewToPlan(t.planToView(p, 0.07))
            assertEquals(p.x, back.x, 1e-9)
            assertEquals(p.z, back.z, 1e-9)
        }
    }

    @Test
    fun `i_m01's center lands where the camera projects it`() {
        val t = PreviewHit.transform(plan, TestFixtures.catalog, MapView(), 728.0, 584.0, 1600.0, 0.0)
        val bed = plan.item("i_m01")!!
        val site = SiteFrame.toSite(bed.position, t.psi0Deg)
        val expected = t.rootOffset + PreviewCamera.basis(52.0, 33.0).toView(Vec3(site.x, 0.07, site.z) - t.target) * t.scale
        val actual = t.planToView(bed.position, 0.07)
        assertEquals(expected.x, actual.x, 1e-12)
        assertEquals(expected.y, actual.y, 1e-12)
        assertEquals(expected.z, actual.z, 1e-12)
        assertEquals(25.435 / 1600.0, t.scale, 1e-6)
    }

    @Test
    fun `PlanFrame turns plan into site coordinates`() {
        val psi0 = SiteFrame.psi0(plan.plot)
        assertEquals(-29.66, psi0, 0.01)
        val site = SiteFrame.toSite(Vec2(9.2953, 9.1489), psi0)
        assertEquals(3.55, site.x, 0.005)
        assertEquals(12.55, site.z, 0.005)
    }

    @Test
    fun `a plan never viewed targets the fit box's center`() {
        val psi0 = SiteFrame.psi0(plan.plot)
        val box = PreviewFit.box(plan, TestFixtures.catalog, psi0)
        val target = PreviewHit.targetOf(plan, MapView(), box, psi0)
        val site = SiteFrame.toSite(target, psi0)
        assertEquals(box.center.x, site.x, 1e-9)
        assertEquals(box.center.z, site.z, 1e-9)
    }

    @Test
    fun `in front the lawn's far edge sits on the surface, behind the fit box's nearest corner sits just behind it`() {
        val surface = -0.256
        val view = MapView()
        val front = PreviewHit.transform(plan, TestFixtures.catalog, view, 728.0, 584.0, 1250.0, 0.20, surfaceZ = surface)
        val behind =
            PreviewHit.transform(plan, TestFixtures.catalog, view, 728.0, 584.0, 1250.0, 0.0, surfaceZ = surface, seat = DioramaSeat.BEHIND)
        val box = PreviewFit.box(plan, TestFixtures.catalog, SiteFrame.psi0(plan.plot))
        val nearest = box.corners().maxOf { behind.siteToView(it).z }
        assertEquals(surface - 0.005, nearest, 1e-9)
        // The box stands in front of the surface in the first, behind it in the second.
        assert(box.corners().minOf { front.siteToView(it).z } > surface - 0.05)
        assert(box.corners().maxOf { behind.siteToView(it).z } < surface)
    }

    private companion object {
        const val SEED = 6
        const val VIEWS = 20
    }
}
