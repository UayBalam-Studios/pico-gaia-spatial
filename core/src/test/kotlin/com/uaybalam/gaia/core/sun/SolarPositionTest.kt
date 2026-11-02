package com.uaybalam.gaia.core.sun

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Test

class SolarPositionTest {
    private fun at(lat: Double, lon: Double, utc: String) = SolarPosition.at(lat, lon, Instant.parse(utc).toEpochMilli())

    private fun check(lat: Double, lon: Double, utc: String, az: Double, el: Double) {
        val sun = at(lat, lon, utc)
        assertEquals("$utc az", az, sun.azimuthDeg, TOLERANCE)
        assertEquals("$utc el", el, sun.elevationDeg, TOLERANCE)
    }

    @Test
    fun `matches FR-27's references`() {
        check(20.0, -100.0, "2026-06-21T18:00:00Z", 68.64, 79.69)
        check(20.0, -100.0, "2026-12-21T18:00:00Z", 167.44, 45.58)
        check(20.0, -100.0, "2026-03-20T15:00:00Z", 102.59, 30.92)
        check(55.95, -3.19, "2026-06-21T12:00:00Z", 173.79, 57.38)
        check(-33.87, 151.21, "2026-01-15T02:00:00Z", 4.66, 77.24)
    }

    @Test
    fun `the sun goes below the horizon`() {
        assertEquals(-13.56, at(20.0, -100.0, "2026-06-21T11:00:00Z").elevationDeg, TOLERANCE)
    }

    @Test
    fun `mockup 07's evening`() {
        check(20.0, -100.0, "2026-06-22T00:00:00Z", 289.34, 17.03)
    }

    private companion object {
        const val TOLERANCE = 0.05
    }
}
