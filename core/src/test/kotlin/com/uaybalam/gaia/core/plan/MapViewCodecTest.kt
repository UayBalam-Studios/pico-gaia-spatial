package com.uaybalam.gaia.core.plan

import com.uaybalam.gaia.core.TestFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** FR-03's view fields in the plan file (DATA-03). */
class MapViewCodecTest {
    @Test
    fun `a file without the preview's view reads 52 and 33`() {
        val plan = (PlanCodec.decode(TestFixtures.resource("/plan/plan_v1.json")) as PlanRead.Ok).plan
        assertEquals(52.0, plan.map.azimuthDeg, 0.0)
        assertEquals(33.0, plan.map.elevationDeg, 0.0)
        assertEquals(7.31, plan.map.centerX, 0.0)
    }

    @Test
    fun `a written file carries both and reads them back`() {
        val plan = TestFixtures.plan().copy(map = MapView(2, 3.5, -1.25, false, 97.0, 41.5))
        val text = PlanCodec.encode(plan)
        assertTrue(text.contains("\"azimuthDeg\":97.0"))
        assertTrue(text.contains("\"elevationDeg\":41.5"))
        assertEquals(plan.map, (PlanCodec.decode(text) as PlanRead.Ok).plan.map)
    }
}
