package com.uaybalam.gaia.core.plan

import com.uaybalam.gaia.core.TestFixtures
import com.uaybalam.gaia.core.geo.GeoPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** FR-36 and PRIV-02: what an exported plan file carries. */
class ExportFieldsTest {
    private val plan =
        TestFixtures.mockupPlan.let { p ->
            p.copy(
                plot = p.plot.copy(location = GeoPoint(20.5, -100.25)),
                site = p.site.copy(markers = p.site.markers.map { it.copy(anchorId = "anchor-${it.id}") }),
            )
        }

    @Test
    fun `the location stays out unless asked for`() {
        val text = ExportFields.encode(plan, includeLocation = false)
        assertTrue(text.contains("\"location\":null"))
        assertFalse(text.contains("20.5"))
        val with = ExportFields.encode(plan, includeLocation = true)
        assertEquals(GeoPoint(20.5, -100.25), (PlanCodec.decode(with) as PlanRead.Ok).plan.plot.location)
    }

    @Test
    fun `no anchor id ever leaves the headset`() {
        for (include in listOf(false, true)) {
            val back = (PlanCodec.decode(ExportFields.encode(plan, include)) as PlanRead.Ok).plan
            assertTrue(back.site.markers.all { it.anchorId == null })
            assertEquals(2, back.site.markers.size)
        }
    }
}
