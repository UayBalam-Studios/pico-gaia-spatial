package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.config.DockConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionStateTest {
    @Test
    fun oneMeterPerSecond() {
        val motion = MotionState()
        motion.update(0, 0.0, 0.0)
        motion.update(1000, 1.0, 0.0)
        assertEquals(1.0, motion.speedMps, DELTA)
    }

    @Test
    fun speedIsMeasuredOverTheWindow() {
        val motion = MotionState()
        var t = 0L
        var x = 0.0
        while (t <= 1000) {
            motion.update(t, x, 0.0)
            t += FRAME_MS
            x += FRAME_MS / 1000.0
        }
        assertEquals(1.0, motion.speedMps, DELTA)
        assertEquals(0L, motion.stillMs(t))
    }

    @Test
    fun aStopStartsTheStillTimeFromZeroAndCrossesOnSchedule() {
        val motion = MotionState()
        var t = 0L
        var x = 0.0
        while (t < 1000) {
            motion.update(t, x, 0.0)
            t += FRAME_MS
            x += FRAME_MS / 1000.0
        }
        val stoppedAt = t
        var crossedAt = -1L
        var lastStill = 0L
        while (t < stoppedAt + 2000) {
            motion.update(t, x, 0.0)
            val still = motion.stillMs(t)
            assertTrue("still time never shrinks", still >= lastStill)
            lastStill = still
            if (crossedAt < 0 && still >= DockConfig.STILL_MS) crossedAt = t
            t += FRAME_MS
        }
        // The window still holds walking samples for up to 300 ms after the stop.
        assertTrue("crossed at $crossedAt", crossedAt in (stoppedAt + DockConfig.STILL_MS)..(stoppedAt + DockConfig.STILL_MS + DockConfig.WALK_WINDOW_MS))
    }

    @Test
    fun headTurnsAloneDoNotCountAsWalking() {
        val motion = MotionState()
        var t = 0L
        while (t < 1000) {
            // The heading isn't an input: only x and z go in, and they don't change.
            motion.update(t, 3.0, -2.0)
            t += FRAME_MS
        }
        assertEquals(0.0, motion.speedMps, DELTA)
        assertTrue(motion.stillMs(t) >= 900)
    }

    private companion object {
        const val DELTA = 0.02
        const val FRAME_MS = 20L
    }
}
