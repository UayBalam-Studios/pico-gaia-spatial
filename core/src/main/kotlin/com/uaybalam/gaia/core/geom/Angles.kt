package com.uaybalam.gaia.core.geom

import kotlin.math.abs

/** Angle helpers in degrees. */
object Angles {
    /** [deg] wrapped into [0, 360). */
    fun normalize(deg: Double): Double {
        val wrapped = deg % FULL_TURN
        return if (wrapped < 0) wrapped + FULL_TURN else wrapped
    }

    /** The signed shortest turn from [from] to [to], in (−180, 180]. */
    fun shortest(from: Double, to: Double): Double {
        val delta = normalize(to - from)
        return if (delta > HALF_TURN) delta - FULL_TURN else delta
    }

    /** The size of the shortest turn between two angles, in [0, 180]. */
    fun between(a: Double, b: Double): Double = abs(shortest(a, b))

    private const val FULL_TURN = 360.0
    private const val HALF_TURN = 180.0
}
