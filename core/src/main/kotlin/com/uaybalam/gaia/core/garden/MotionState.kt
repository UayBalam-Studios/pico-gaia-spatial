package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.config.DockConfig
import kotlin.math.hypot

/**
 * The head's horizontal speed over the last [DockConfig.WALK_WINDOW_MS] and how long it has stayed below
 * [DockConfig.WALK_SPEED_MPS] (FR-31). Head turns don't count: only x and z go in. [update] runs every frame and
 * allocates nothing.
 */
class MotionState {
    private val times = LongArray(CAPACITY)
    private val xs = DoubleArray(CAPACITY)
    private val zs = DoubleArray(CAPACITY)
    private var newest = -1
    private var count = 0
    private var stillSinceMs = NOT_STILL

    /** Meters per second over the window, or over the two newest samples when they're farther apart than it. */
    var speedMps = 0.0
        private set

    fun update(tMs: Long, x: Double, z: Double) {
        newest = (newest + 1) % CAPACITY
        times[newest] = tMs
        xs[newest] = x
        zs[newest] = z
        if (count < CAPACITY) count++
        speedMps = measureSpeed(tMs, x, z)
        if (speedMps < DockConfig.WALK_SPEED_MPS) {
            if (stillSinceMs == NOT_STILL) stillSinceMs = tMs
        } else {
            stillSinceMs = NOT_STILL
        }
    }

    /** How long the speed has stayed below the walking speed, or 0 while walking. */
    fun stillMs(nowMs: Long): Long = if (stillSinceMs == NOT_STILL) 0L else nowMs - stillSinceMs

    fun reset() {
        newest = -1
        count = 0
        speedMps = 0.0
        stillSinceMs = NOT_STILL
    }

    private fun measureSpeed(tMs: Long, x: Double, z: Double): Double {
        var reference = -1
        for (back in 1 until count) {
            reference = (newest - back + CAPACITY) % CAPACITY
            if (tMs - times[reference] >= DockConfig.WALK_WINDOW_MS) break
        }
        if (reference < 0) return 0.0
        val dtMs = tMs - times[reference]
        if (dtMs <= 0) return speedMps
        return hypot(x - xs[reference], z - zs[reference]) * MS_PER_S / dtMs
    }

    private companion object {
        const val CAPACITY = 64
        const val NOT_STILL = Long.MIN_VALUE
        const val MS_PER_S = 1000.0
    }
}
