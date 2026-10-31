package com.uaybalam.gaia.core.money

import org.junit.Assert.assertEquals
import org.junit.Test

class RegionDefaultsTest {
    @Test
    fun `maps the locale's country to a region`() {
        assertEquals(Region.MX, RegionDefaults.fromCountry("MX"))
        assertEquals(Region.UK, RegionDefaults.fromCountry("GB"))
        assertEquals(Region.US, RegionDefaults.fromCountry("US"))
        assertEquals(Region.US, RegionDefaults.fromCountry("DE"))
        assertEquals(Region.US, RegionDefaults.fromCountry(""))
    }
}
