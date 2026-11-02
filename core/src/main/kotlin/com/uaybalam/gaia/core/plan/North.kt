package com.uaybalam.gaia.core.plan

import com.uaybalam.gaia.core.geom.Angles
import com.uaybalam.gaia.core.geom.Vec2
import java.util.Locale
import kotlin.math.cos
import kotlin.math.round
import kotlin.math.sin

/** The map top's bearing (FR-26). */
object North {
    /** In [0, 360), with one decimal. */
    fun normalized(deg: Double): Double = Angles.normalize(round(Angles.normalize(deg) * TENTHS) / TENTHS)

    /** "I'm facing north" with plan heading [headingDeg]: N = (−90 − hP) mod 360. */
    fun faced(headingDeg: Double): Double = normalized(FACED_OFFSET_DEG - headingDeg)

    /** The direction to true north in the plan frame, when the map's top (plan −Z) has bearing [deg]. */
    fun direction(deg: Double): Vec2 {
        val radians = Math.toRadians(deg)
        return Vec2(-sin(radians), -cos(radians))
    }

    /** One decimal, as `north_set` and `sun_updated` write degrees. Null stays null. */
    fun text(deg: Double?): String? = deg?.let { String.format(Locale.US, "%.1f", it) }

    private const val TENTHS = 10.0
    private const val FACED_OFFSET_DEG = -90.0
}
