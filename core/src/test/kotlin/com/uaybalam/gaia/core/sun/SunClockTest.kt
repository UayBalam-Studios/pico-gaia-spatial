package com.uaybalam.gaia.core.sun

import com.uaybalam.gaia.core.plan.SunMode
import com.uaybalam.gaia.core.plan.SunSettings
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SunClockTest {
    private val mexico = ZoneId.of("America/Mexico_City")
    private val now = Instant.parse("2026-11-01T18:30:00Z").toEpochMilli()

    @Test
    fun `the clock text has two digits on each side`() {
        assertEquals("04:00", SunClock.clockText(240))
        assertEquals("18:00", SunClock.clockText(1080))
        assertEquals("23:00", SunClock.clockText(1380))
        assertEquals("07:15", SunClock.clockText(435))
    }

    @Test
    fun `now is the current time`() {
        val sun = SunSettings(SunMode.NOW, LocalDate.of(2026, 6, 21), 720)
        assertEquals(now, SunClock.instantMs(sun, now, mexico))
        assertEquals(12 * 60 + 30, SunClock.minuteOfDay(sun, now, mexico))
    }

    @Test
    fun `chosen is that date and minute in the time zone`() {
        val sun = SunSettings(SunMode.CHOSEN, LocalDate.of(2026, 6, 21), 720)
        assertEquals(Instant.parse("2026-06-21T18:00:00Z").toEpochMilli(), SunClock.instantMs(sun, now, mexico))
        assertEquals(720, SunClock.minuteOfDay(sun, now, mexico))
    }

    @Test
    fun `chosen with no date is today`() {
        val sun = SunSettings(SunMode.CHOSEN, null, 60)
        assertEquals(Instant.parse("2026-11-01T07:00:00Z").toEpochMilli(), SunClock.instantMs(sun, now, mexico))
    }

    @Test
    fun `the slider stops every 15 minutes from 04 00 to 23 00`() {
        assertEquals(240, SunClock.sliderMinute(100.0))
        assertEquals(1380, SunClock.sliderMinute(1439.0))
        assertEquals(1080, SunClock.sliderMinute(1082.0))
        assertEquals(1095, SunClock.sliderMinute(1090.0))
    }

    @Test
    fun `the time zone note shows past 30 degrees`() {
        val minusSix = -6 * 3600
        assertFalse(SunClock.zoneDiffers(-100.0, minusSix))
        assertFalse(SunClock.zoneDiffers(-119.9, minusSix))
        assertTrue(SunClock.zoneDiffers(-120.1, minusSix))
        assertTrue(SunClock.zoneDiffers(151.21, minusSix))
    }

    @Test
    fun `the time zone note wraps around the date line`() {
        assertFalse(SunClock.zoneDiffers(-175.0, 12 * 3600))
    }
}
