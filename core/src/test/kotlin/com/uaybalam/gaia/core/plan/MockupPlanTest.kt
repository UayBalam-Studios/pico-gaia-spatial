package com.uaybalam.gaia.core.plan

import com.uaybalam.gaia.core.TestFixtures
import com.uaybalam.gaia.core.editor.FenceEdge
import com.uaybalam.gaia.core.garden.MarkerId
import com.uaybalam.gaia.core.geom.Polygon
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.money.MoneyFormat
import com.uaybalam.gaia.core.money.Region
import com.uaybalam.gaia.core.units.UnitSystem
import com.uaybalam.gaia.core.units.Units
import org.junit.Assert.assertEquals
import org.junit.Test

/** §6.8's plan, drawn in every mockup (D-50). */
class MockupPlanTest {
    private val plan: Plan =
        (PlanCodec.decode(javaClass.getResource("/plan/mockup_homestead.json")!!.readText()) as PlanRead.Ok).plan

    @Test
    fun `it has the mockups' items and cost`() {
        assertEquals(33, plan.items.size)
        val totals = PlanTotals.of(plan, TestFixtures.catalog)
        assertEquals("$29,825 MXN", MoneyFormat.format(totals.total, Region.MX))
        assertEquals(7200, totals.rows.first { it.type.id == "fence" }.subtotal)
    }

    @Test
    fun `its boundary measures as drawn`() {
        val polygon = Polygon(plan.plot.vertices)
        assertEquals(339.60, polygon.area(), 0.01)
        assertEquals("340 m²", Units.area(polygon.area(), UnitSystem.METRIC))
        assertEquals(74.70, polygon.perimeter(), 0.01)
    }

    @Test
    fun `its markers are 15_16 m apart`() {
        val a = plan.site.marker(MarkerId.A)!!
        val b = plan.site.marker(MarkerId.B)!!
        assertEquals(15.16, Vec2(a.x, a.z).distanceTo(Vec2(b.x, b.z)), 0.01)
    }

    @Test
    fun `fencing A to B takes 12 panels and matches the fixture's`() {
        val catalog = TestFixtures.catalog
        val panel = catalog["fence"]!!
        val length = plan.plot.vertices[0].distanceTo(plan.plot.vertices[1])
        val count = FenceEdge.panelCount(length, panel.footprintW)
        assertEquals(12, count)
        assertEquals("$7,200 MXN", MoneyFormat.format(count * panel.price.inRegion(Region.MX), Region.MX))
        val laid = FenceEdge.layout(plan.plot.vertices, 0, panel.footprintW)
        val fences = plan.items.filter { it.typeId == "fence" }
        laid.forEachIndexed { k, at ->
            assertEquals(fences[k].x, at.x, 0.001)
            assertEquals(fences[k].z, at.z, 0.001)
            assertEquals(fences[k].yawDeg, at.yawDeg, 0.01)
        }
    }

    @Test
    fun `its site frame gives the mockups' size and positions`() {
        val psi0 = SiteFrame.psi0(plan.plot)
        assertEquals(-29.66, psi0, 0.01)
        val size = SiteFrame.size(plan.plot)
        val chip =
            Units.lengthBare(size.width, plan.units) + " × " + Units.length(size.depth, plan.units) + " · " +
                Units.area(Polygon(plan.plot.vertices).area(), plan.units) + " · Walked"
        assertEquals("15.65 × 21.70 m · 340 m² · Walked", chip)
        val bed = plan.item("i_m01")!!
        val site = SiteFrame.toSite(bed.position, psi0)
        assertEquals("3.55 m", Units.length(site.x, plan.units))
        assertEquals("12.55 m", Units.length(site.z, plan.units))
        assertEquals(0.0, SiteFrame.siteYaw(bed.yawDeg, psi0), 0.01)
        val spigot = plan.pins.first { it.label == "Water spigot" }
        val pin = SiteFrame.toSite(Vec2(spigot.x, spigot.z), psi0)
        assertEquals(2.43, pin.x, 0.01)
        assertEquals(17.45, pin.z, 0.01)
    }
}
