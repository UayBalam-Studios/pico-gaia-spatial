package com.uaybalam.gaia.core.plan

import com.uaybalam.gaia.core.TestFixtures
import com.uaybalam.gaia.core.editor.Duplicator
import com.uaybalam.gaia.core.editor.Nudge
import com.uaybalam.gaia.core.editor.NudgeDir
import com.uaybalam.gaia.core.editor.Snap
import com.uaybalam.gaia.core.editor.SnapSettings
import com.uaybalam.gaia.core.garden.PlaceMath
import com.uaybalam.gaia.core.garden.UserPose
import com.uaybalam.gaia.core.geom.Vec2
import org.junit.Assert.assertEquals
import org.junit.Test

class SiteFrameTest {
    private val square = listOf(Vec2(-5.0, -5.0), Vec2(5.0, -5.0), Vec2(5.0, 5.0), Vec2(-5.0, 5.0))

    @Test
    fun `no boundary and a square sit at 0`() {
        assertEquals(0.0, SiteFrame.psi0(Plot()), EPS)
        assertEquals(0.0, SiteFrame.psi0(square), EPS)
    }

    @Test
    fun `an edge's direction wraps into the quarter turn around 0`() {
        assertEquals(30.0, SiteFrame.wrap(120.0), EPS)
        assertEquals(-45.0, SiteFrame.wrap(135.0), EPS)
        assertEquals(-29.66, SiteFrame.wrap(-119.66), EPS)
    }

    @Test
    fun `the longest edge wins and a tie goes to the first`() {
        val long = listOf(Vec2(0.0, 0.0), Vec2(2.0, 0.0), Vec2(2.0, 10.0), Vec2(0.0, 10.0))
        assertEquals(-0.0, SiteFrame.psi0(long), EPS)
        val turned = listOf(Vec2(0.0, 0.0), Vec2(8.66, 5.0), Vec2(7.66, 6.73), Vec2(-1.0, 1.73))
        assertEquals(30.0, SiteFrame.psi0(turned), ROUGH)
    }

    @Test
    fun `site and plan coordinates convert both ways`() {
        val p = Vec2(9.2953, 9.1489)
        val back = SiteFrame.toPlan(SiteFrame.toSite(p, PSI0), PSI0)
        assertEquals(p.x, back.x, EPS)
        assertEquals(p.z, back.z, EPS)
        assertEquals(0.0, SiteFrame.siteYaw(330.34, PSI0), EPS)
    }

    @Test
    fun `snapping runs along the site frame's axes`() {
        val snapped = Snap.point(Vec2(9.2953, 9.1489), SnapSettings(true, 0.25), PSI0)
        assertEquals(9.2271, snapped.x, ROUGH)
        assertEquals(9.1302, snapped.z, ROUGH)
    }

    @Test
    fun `a placing yaw rounds in the site frame`() {
        // v = (−2, 3), so the raw yaw is 33.69°.
        val yaw = PlaceMath.faceUser(Vec2(2.0, 2.0), UserPose(Vec2(0.0, 5.0), 270.0), PSI0)
        assertEquals(30.34, yaw, ROUGH)
    }

    @Test
    fun `a boundary change logs a new turn and leaves items alone`() {
        val bed = PlacedItem("i_1", "bed", 3.0, 4.0, 0.0)
        val plan = TestFixtures.plan().copy(items = listOf(bed))
        val long = listOf(Vec2(0.0, 0.0), Vec2(8.66, 5.0), Vec2(7.66, 6.73), Vec2(-1.0, 1.73))
        val result = PlanReducer.reduce(plan, PlanAction.SetBoundary(long), TestFixtures.context())
        assertEquals(30.0, result.events.first { it.name == "site_frame" }["psi0"] as Double, ROUGH)
        assertEquals(listOf(bed), result.plan.items)
    }

    @Test
    fun `a boundary change that keeps the turn logs none`() {
        val plan = TestFixtures.plan()
        val first = PlanReducer.reduce(plan, PlanAction.SetRect(10.0, 10.0), TestFixtures.context())
        assertEquals(null, first.events.firstOrNull { it.name == "site_frame" })
    }

    @Test
    fun `nudges and duplicates stay on the site grid`() {
        val settings = SnapSettings(true, 0.25)
        val from = Snap.point(Vec2(9.2953, 9.1489), settings, PSI0)
        val nudged = Nudge.target(from, NudgeDir.RIGHT, 270.0 + PSI0, settings, PSI0)
        val site = SiteFrame.toSite(nudged, PSI0)
        assertEquals(3.75, site.x, ROUGH)
        assertEquals(12.50, site.z, ROUGH)
        val bed = PlacedItem("i_1", "bed", from.x, from.z, 330.34)
        val copy = SiteFrame.toSite(Duplicator.position(bed, listOf(bed), TestFixtures.catalog, settings, PSI0), PSI0)
        assertEquals(5.50, copy.x, ROUGH)
        assertEquals(12.50, copy.z, ROUGH)
    }

    private companion object {
        const val PSI0 = -29.66
        const val EPS = 1e-9
        const val ROUGH = 1e-3
    }
}
