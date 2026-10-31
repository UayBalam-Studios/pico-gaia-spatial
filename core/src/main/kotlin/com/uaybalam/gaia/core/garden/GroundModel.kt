package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.config.GroundConfig
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * The ground-check offset (FR-06, FR-08). It stays a whole multiple of its 0.02 m step: rounded to the nearest step
 * after each change, with limits compared at a 1e-9 tolerance, so 25 steps reach exactly 0.50.
 */
object GroundModel {
    /** The offset one step above [offset], or [offset] itself at the limit. */
    fun raised(offset: Double): Double = stepped(offset, 1)

    /** The offset one step below [offset], or [offset] itself at the limit. */
    fun lowered(offset: Double): Double = stepped(offset, -1)

    private fun stepped(offset: Double, direction: Int): Double {
        val steps = (offset / GroundConfig.CHECK_STEP_M).roundToLong() + direction
        val next = steps * GroundConfig.CHECK_STEP_M
        return if (abs(next) > GroundConfig.CHECK_MAX_M + TOLERANCE) offset else next
    }

    private const val TOLERANCE = 1e-9
}
