package com.uaybalam.gaia.core.plan

import com.uaybalam.gaia.core.TestFixtures
import com.uaybalam.gaia.core.geo.GeoPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class NorthTest {
    private val ctx = TestFixtures.context()
    private val plan = TestFixtures.plan()

    private fun reduce(action: PlanAction, start: Plan = plan) = PlanReducer.reduce(start, action, ctx)

    @Test
    fun `facing north matches FR-26's references`() {
        assertEquals(0.0, North.faced(270.0), 0.0)
        assertEquals(270.0, North.faced(0.0), 0.0)
        assertEquals(180.0, North.faced(90.0), 0.0)
    }

    @Test
    fun `true north points the right way on the plan`() {
        assertEquals(-1.0, North.direction(0.0).z, 1e-9)
        assertEquals(-1.0, North.direction(90.0).x, 1e-9)
        assertEquals(1.0, North.direction(180.0).z, 1e-9)
    }

    @Test
    fun `a typed location reads either separator and minus sign`() {
        assertEquals(GeoPoint(20.5, -100.25), GeoPoint.parse(" 20,5 ", "−100.25"))
        assertNull(GeoPoint.parse("91", "0"))
        assertNull(GeoPoint.parse("0", "181"))
        assertNull(GeoPoint.parse("north", "0"))
        assertNull(GeoPoint.parse("", ""))
    }

    @Test
    fun `typed north is normalized to one decimal`() {
        val result = reduce(PlanAction.SetNorth(361.0, NorthSource.TYPED))
        assertEquals(1.0, result.plan.plot.northBearingDeg!!, 0.0)
        assertEquals(NorthSource.TYPED, result.plan.plot.northSource)
        assertEquals(359.9, reduce(PlanAction.SetNorth(-0.14, NorthSource.TYPED)).plan.plot.northBearingDeg!!, 1e-9)
        assertEquals(0.0, reduce(PlanAction.SetNorth(359.97, NorthSource.TYPED)).plan.plot.northBearingDeg!!, 0.0)
    }

    @Test
    fun `north logs one decimal and its source`() {
        assertEquals("EVT north_set deg=0.0 source=TYPED", reduce(PlanAction.SetNorth(0.0, NorthSource.TYPED)).events.single().toString())
    }

    @Test
    fun `clearing north leaves no source`() {
        val set = reduce(PlanAction.SetNorth(40.0, NorthSource.FACED)).plan
        val result = reduce(PlanAction.SetNorth(null, NorthSource.TYPED), set)
        assertNull(result.plan.plot.northBearingDeg)
        assertEquals(NorthSource.NONE, result.plan.plot.northSource)
        assertEquals("EVT north_set deg=- source=NONE", result.events.single().toString())
    }

    @Test
    fun `the same north changes nothing`() {
        val set = reduce(PlanAction.SetNorth(40.0, NorthSource.TYPED)).plan
        assertSame(set, reduce(PlanAction.SetNorth(40.0, NorthSource.TYPED), set).plan)
    }

    @Test
    fun `location rounds to 6 decimals and logs no coordinates`() {
        val result = reduce(PlanAction.SetLocation(GeoPoint(20.12345678, -100.87654321)))
        assertEquals(GeoPoint(20.123457, -100.876543), result.plan.plot.location)
        val line = result.events.single().toString()
        assertEquals("EVT location_set state=set", line)
        assertFalse(line.contains("20.1"))
    }

    @Test
    fun `location can be cleared`() {
        val set = reduce(PlanAction.SetLocation(GeoPoint(20.0, -100.0))).plan
        val result = reduce(PlanAction.SetLocation(null), set)
        assertNull(result.plan.plot.location)
        assertEquals("EVT location_set state=cleared", result.events.single().toString())
    }

    @Test
    fun `a location out of range is refused`() {
        for (bad in listOf(GeoPoint(90.5, 0.0), GeoPoint(-91.0, 0.0), GeoPoint(0.0, 180.5), GeoPoint(0.0, -181.0))) {
            val result = reduce(PlanAction.SetLocation(bad))
            assertEquals(Rejection.OUT_OF_RANGE, result.rejection)
            assertSame(plan, result.plan)
        }
    }

    @Test
    fun `both record for undo`() {
        assertEquals("set_location", PlanAction.SetLocation(null).undoName)
        assertEquals("set_north", PlanAction.SetNorth(null, NorthSource.NONE).undoName)
    }

    @Test
    fun `undo logs what changed, and a north change isn't a boundary change`() {
        val plot = plan.plot
        val moved = plot.copy(northBearingDeg = 40.0, northSource = NorthSource.TYPED, location = GeoPoint(1.0, 2.0))
        val names = PlotEvents.changed(moved, plot).map { it.name }
        assertEquals(listOf("location_set", "north_set"), names)
        assertTrue(PlotEvents.changed(plot, plot).isEmpty())
    }
}
