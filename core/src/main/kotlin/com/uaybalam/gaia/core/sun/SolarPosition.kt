package com.uaybalam.gaia.core.sun

import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/** Where the sun is: azimuth clockwise from north and elevation above the horizon, in degrees. */
data class SunAngles(val azimuthDeg: Double, val elevationDeg: Double)

/** NOAA's spreadsheet algorithm, without refraction (FR-27). Pure, with the instant passed in. */
object SolarPosition {
    fun at(latDeg: Double, lonDeg: Double, epochMs: Long): SunAngles {
        val jd = (epochMs - J2000_EPOCH_MS).toDouble() / MS_PER_DAY + J2000
        val t = (jd - J2000) / DAYS_PER_CENTURY
        val l0 = (280.46646 + t * (36000.76983 + 0.0003032 * t)).mod(FULL_TURN)
        val m = 357.52911 + t * (35999.05029 - 0.0001537 * t)
        val e = 0.016708634 - t * (0.000042037 + 0.0000001267 * t)
        val c =
            sinDeg(m) * (1.914602 - t * (0.004817 + 0.000014 * t)) +
                sinDeg(2 * m) * (0.019993 - 0.000101 * t) +
                0.000289 * sinDeg(3 * m)
        val omega = 125.04 - 1934.136 * t
        val lambda = l0 + c - 0.00569 - 0.00478 * sinDeg(omega)
        val e0 = 23 + (26 + (21.448 - t * (46.815 + t * (0.00059 - 0.001813 * t))) / 60) / 60
        val epsilon = e0 + 0.00256 * cosDeg(omega)
        val delta = asin(sinDeg(epsilon) * sinDeg(lambda))
        val y = tan(Math.toRadians(epsilon) / 2).let { it * it }
        val eot =
            4 * Math.toDegrees(
                y * sinDeg(2 * l0) - 2 * e * sinDeg(m) + 4 * e * y * sinDeg(m) * cosDeg(2 * l0) -
                    0.5 * y * y * sinDeg(4 * l0) - 1.25 * e * e * sinDeg(2 * m),
            )
        val utcMinutes = epochMs.mod(MS_PER_DAY).toDouble() / MS_PER_MINUTE
        val trueSolarTime = (utcMinutes + eot + 4 * lonDeg).mod(MINUTES_PER_DAY)
        val hour = Math.toRadians(trueSolarTime / 4 - 180)
        val phi = Math.toRadians(latDeg)
        val elevation = 90 - Math.toDegrees(acos((sin(phi) * sin(delta) + cos(phi) * cos(delta) * cos(hour)).coerceIn(-1.0, 1.0)))
        val azimuth = (Math.toDegrees(atan2(sin(hour), cos(hour) * sin(phi) - tan(delta) * cos(phi))) + 180).mod(FULL_TURN)
        return SunAngles(azimuth, elevation)
    }

    private fun sinDeg(deg: Double) = sin(Math.toRadians(deg))

    private fun cosDeg(deg: Double) = cos(Math.toRadians(deg))

    /** 2000-01-01T12:00Z. */
    private const val J2000_EPOCH_MS = 946_728_000_000L
    private const val J2000 = 2451545.0
    private const val DAYS_PER_CENTURY = 36525.0
    private const val MS_PER_DAY = 86_400_000L
    private const val MS_PER_MINUTE = 60_000.0
    private const val MINUTES_PER_DAY = 1440.0
    private const val FULL_TURN = 360.0
}
