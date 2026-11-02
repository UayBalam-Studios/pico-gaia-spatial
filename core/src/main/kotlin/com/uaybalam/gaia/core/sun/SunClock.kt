package com.uaybalam.gaia.core.sun

import com.uaybalam.gaia.core.config.SunConfig
import com.uaybalam.gaia.core.plan.SunMode
import com.uaybalam.gaia.core.plan.SunSettings
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale
import kotlin.math.abs
import kotlin.math.round

/** Which instant the sun tool shows (FR-27, D-42), with the current time and the time zone passed in. */
object SunClock {
    /** NOW is the current time; CHOSEN is the chosen date (default today) at the slider's minute in [zone]. */
    fun instantMs(sun: SunSettings, nowMs: Long, zone: ZoneId): Long =
        when (sun.mode) {
            SunMode.NOW -> nowMs
            SunMode.CHOSEN ->
                LocalDateTime.of(chosenDate(sun, nowMs, zone), LocalTime.MIDNIGHT)
                    .plusMinutes(sun.minuteOfDay.toLong())
                    .atZone(zone)
                    .toInstant()
                    .toEpochMilli()
        }

    fun chosenDate(sun: SunSettings, nowMs: Long, zone: ZoneId): LocalDate = sun.date ?: localDate(nowMs, zone)

    fun localDate(nowMs: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()

    /** The clock minute `sun_updated` reports. */
    fun minuteOfDay(sun: SunSettings, nowMs: Long, zone: ZoneId): Int =
        when (sun.mode) {
            SunMode.NOW -> Instant.ofEpochMilli(nowMs).atZone(zone).toLocalTime().let { it.hour * MINUTES_PER_HOUR + it.minute }
            SunMode.CHOSEN -> sun.minuteOfDay
        }

    /** The nearest slider stop (UI-21). */
    fun sliderMinute(minute: Double): Int {
        val step = SunConfig.SLIDER_STEP_MIN
        return (round(minute / step).toInt() * step).coerceIn(SunConfig.SLIDER_MIN_MINUTE, SunConfig.SLIDER_MAX_MINUTE)
    }

    /** "18:00", for the slider's value and ends. */
    fun clockText(minute: Int): String = String.format(Locale.US, "%02d:%02d", minute / MINUTES_PER_HOUR, minute % MINUTES_PER_HOUR)

    /** Whether the plot's longitude is over `TZ_WARN_DEG` from the time zone's offset × 15° (D-42). */
    fun zoneDiffers(lonDeg: Double, offsetSeconds: Int): Boolean {
        val zoneLon = offsetSeconds / SECONDS_PER_HOUR * DEG_PER_HOUR
        val apart = abs((lonDeg - zoneLon).mod(FULL_TURN))
        return minOf(apart, FULL_TURN - apart) > SunConfig.TZ_WARN_DEG
    }

    private const val MINUTES_PER_HOUR = 60
    private const val SECONDS_PER_HOUR = 3600.0
    private const val DEG_PER_HOUR = 15.0
    private const val FULL_TURN = 360.0
}
