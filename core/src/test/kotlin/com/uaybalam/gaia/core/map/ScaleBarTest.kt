package com.uaybalam.gaia.core.map

import com.uaybalam.gaia.core.units.UnitSystem
import org.junit.Assert.assertEquals
import org.junit.Test

/** FR-32's scale bar. */
class ScaleBarTest {
    @Test
    fun `34 dp per meter shows 2 m or 10 ft`() {
        val metric = ScaleBar.pick(34.0, UnitSystem.METRIC)
        assertEquals("2 m", metric.text)
        assertEquals(68.0, metric.length, 1e-9)
        val imperial = ScaleBar.pick(34.0, UnitSystem.IMPERIAL)
        assertEquals("10 ft", imperial.text)
        assertEquals(103.6, imperial.length, 0.05)
    }

    @Test
    fun `the sheet allows up to 400 px`() {
        val bar = ScaleBar.pick(50.0, UnitSystem.METRIC, 400.0)
        assertEquals("5 m", bar.text)
        assertEquals(250.0, bar.length, 1e-9)
    }

    @Test
    fun `half a meter keeps its decimal`() {
        assertEquals("0.5 m", ScaleBar.pick(200.0, UnitSystem.METRIC).text)
    }
}
