package com.uaybalam.gaia.core.units

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UnitsTest {
    @Test
    fun `metric lengths have two decimals`() {
        assertEquals("3.25 m", Units.length(3.25, UnitSystem.METRIC))
        assertEquals("0.30 m", Units.length(0.30, UnitSystem.METRIC))
        assertEquals("0.00 m", Units.length(-0.001, UnitSystem.METRIC))
    }

    @Test
    fun `imperial lengths are feet and inches`() {
        assertEquals("32 ft 10 in", Units.length(10.0, UnitSystem.IMPERIAL))
        assertEquals("10 ft 8 in", Units.length(3.25, UnitSystem.IMPERIAL))
        assertEquals("1 ft", Units.length(0.30, UnitSystem.IMPERIAL))
        assertEquals("6 ft 3 in", Units.length(1.9, UnitSystem.IMPERIAL))
        assertEquals("33 ft", Units.length(10.0584, UnitSystem.IMPERIAL))
        assertEquals("-1 ft", Units.length(-0.30, UnitSystem.IMPERIAL))
    }

    @Test
    fun `the first of a pair has no metric unit`() {
        assertEquals("1.90", Units.lengthBare(1.9, UnitSystem.METRIC))
        assertEquals("6 ft 3 in", Units.lengthBare(1.9, UnitSystem.IMPERIAL))
    }

    @Test
    fun `the short form has one decimal in metric`() {
        assertEquals("11.6 m", Units.lengthShort(11.62, UnitSystem.METRIC))
        assertEquals("6 ft 3 in", Units.lengthShort(1.9, UnitSystem.IMPERIAL))
    }

    @Test
    fun `metric areas switch to hectares`() {
        assertEquals("100 m²", Units.area(100.0, UnitSystem.METRIC))
        assertEquals("2.50 ha", Units.area(25_000.0, UnitSystem.METRIC))
    }

    @Test
    fun `imperial areas switch to acres`() {
        assertEquals("1,076 ft²", Units.area(100.0, UnitSystem.IMPERIAL))
        assertEquals("6,458 ft²", Units.area(600.0, UnitSystem.IMPERIAL))
        assertEquals("1.00 ac", Units.area(4046.8564224, UnitSystem.IMPERIAL))
        assertEquals("6.18 ac", Units.area(25_000.0, UnitSystem.IMPERIAL))
    }

    @Test
    fun `grid steps read in the unit system's own terms`() {
        assertEquals("0.25 m", Units.gridStep(0.25, UnitSystem.METRIC))
        assertEquals("1.00 m", Units.gridStep(1.0, UnitSystem.METRIC))
        assertEquals("0.5 ft", Units.gridStep(0.1524, UnitSystem.IMPERIAL))
        assertEquals("1 ft", Units.gridStep(0.3048, UnitSystem.IMPERIAL))
        assertEquals("3 ft", Units.gridStep(0.9144, UnitSystem.IMPERIAL))
    }

    @Test
    fun `inputs accept a comma or a dot`() {
        assertEquals(3.25, Units.parseLength("3,25", UnitSystem.METRIC)!!, 1e-12)
        assertEquals(3.25, Units.parseLength(" 3.25 ", UnitSystem.METRIC)!!, 1e-12)
        assertEquals(3.2004, Units.parseLength("10.5", UnitSystem.IMPERIAL)!!, 1e-12)
        assertNull(Units.parseLength("abc", UnitSystem.METRIC))
    }

    @Test
    fun `the default follows the locale's country`() {
        assertEquals(UnitSystem.IMPERIAL, Units.defaultFor("US"))
        assertEquals(UnitSystem.IMPERIAL, Units.defaultFor("LR"))
        assertEquals(UnitSystem.IMPERIAL, Units.defaultFor("MM"))
        assertEquals(UnitSystem.METRIC, Units.defaultFor("MX"))
        assertEquals(UnitSystem.METRIC, Units.defaultFor(""))
    }
}
