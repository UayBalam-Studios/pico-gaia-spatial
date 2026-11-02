package com.uaybalam.gaia.core.editor

import com.uaybalam.gaia.core.TestFixtures
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.plan.Measurement
import com.uaybalam.gaia.core.plan.PlanAction
import com.uaybalam.gaia.core.plan.PlanReducer
import com.uaybalam.gaia.core.plan.Plot
import com.uaybalam.gaia.core.plan.PlotShape
import com.uaybalam.gaia.core.plan.Rejection
import com.uaybalam.gaia.core.plan.Site
import com.uaybalam.gaia.core.plan.SiteMarker
import com.uaybalam.gaia.core.garden.MarkerId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MeasureTest {
    private val square = listOf(Vec2(-5.0, -5.0), Vec2(5.0, -5.0), Vec2(5.0, 5.0), Vec2(-5.0, 5.0))
    private val plan =
        TestFixtures.plan().copy(
            plot = Plot(vertices = square, shape = PlotShape.RECT),
            site = Site(listOf(SiteMarker(MarkerId.A, 1.0, 1.0, "Gate"), SiteMarker(MarkerId.B, 4.0, 1.0, "Tree"))),
        )

    @Test
    fun `a tape measures between its ends`() {
        val result = PlanReducer.reduce(plan, PlanAction.AddMeasurement(Vec2(-5.0, -5.0), Vec2(5.0, 5.0)), TestFixtures.context())
        val event = result.events.single()
        assertEquals("measure_added", event.name)
        assertEquals(0, event["index"])
        assertEquals(14.142, event["length"] as Double, 0.001)
        assertEquals(1, result.plan.measurements.size)
    }

    @Test
    fun `a point near a corner or marker snaps to it`() {
        assertEquals(Vec2(5.0, 5.0), Measure.point(Vec2(4.93, 4.93), plan))
        assertEquals(Vec2(1.0, 1.0), Measure.point(Vec2(1.1, 1.0), plan))
    }

    @Test
    fun `any other point rounds to 1 cm`() {
        assertEquals(Vec2(4.0, 4.0), Measure.point(Vec2(3.996, 4.004), plan))
    }

    @Test
    fun `the 21st measurement is refused`() {
        val full = plan.copy(measurements = List(20) { Measurement(Vec2.ZERO, Vec2(1.0, 0.0)) })
        val result = PlanReducer.reduce(full, PlanAction.AddMeasurement(Vec2.ZERO, Vec2(2.0, 0.0)), TestFixtures.context())
        assertEquals(Rejection.MAX_MEASUREMENTS, result.rejection)
        assertEquals(20, result.plan.measurements.size)
    }

    @Test
    fun `clearing reports how many went`() {
        val two = plan.copy(measurements = List(2) { Measurement(Vec2.ZERO, Vec2(1.0, 0.0)) })
        val result = PlanReducer.reduce(two, PlanAction.ClearMeasurements, TestFixtures.context())
        assertTrue(result.plan.measurements.isEmpty())
        assertEquals(2, result.events.single()["count"])
    }
}
