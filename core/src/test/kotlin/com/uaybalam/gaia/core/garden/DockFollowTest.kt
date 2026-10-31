package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.config.DockConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DockFollowTest {
    /** A dock placed for a head at (0, 1.6, 0) facing −Z. */
    private fun placedDock() = DockFollow().apply { place(0.0, EYE, 0.0, FACING_MINUS_Z) }

    private fun DockFollow.step(
        nowMs: Long,
        x: Double,
        z: Double,
        heading: Double,
        stillMs: Long = STILL,
        busy: Boolean = false,
        reduceMotion: Boolean = false,
    ) = update(nowMs, x, EYE, z, heading, stillMs, busy, reduceMotion)

    @Test
    fun targetIsToTheFrontLeftBelowTheEyes() {
        val dock = DockFollow()
        assertEquals(DockEvent.START, dock.place(0.0, EYE, 0.0, FACING_MINUS_Z))
        assertEquals(-0.4950, dock.x, DELTA)
        assertEquals(1.15, dock.y, DELTA)
        assertEquals(-0.4950, dock.z, DELTA)
    }

    @Test
    fun itFacesTheHead() {
        val dock = placedDock()
        // Local +Z, (−sin yaw, cos yaw), points from the dock back at the head.
        val yaw = Math.toRadians(dock.yawDeg)
        assertEquals(0.7071, -Math.sin(yaw), DELTA)
        assertEquals(0.7071, Math.cos(yaw), DELTA)
    }

    @Test
    fun turningToFacePlusXGlides() {
        val dock = placedDock()
        assertEquals(DockEvent.FOLLOW, dock.step(0, 0.0, 0.0, FACING_PLUS_X))
    }

    @Test
    fun steppingARightDoesNotGlide() {
        val dock = placedDock()
        assertNull(dock.step(0, 0.3, 0.0, FACING_MINUS_Z))
    }

    @Test
    fun steppingForwardAndStoppingGlidesAfterTheStillTime() {
        val dock = placedDock()
        assertNull(dock.step(0, 0.0, -1.0, FACING_MINUS_Z, stillMs = DockConfig.STILL_MS - 1))
        assertEquals(DockEvent.FOLLOW, dock.step(1, 0.0, -1.0, FACING_MINUS_Z, stillMs = DockConfig.STILL_MS))
    }

    @Test
    fun noGlideWhileWalking() {
        val dock = placedDock()
        var t = 0L
        var z = 0.0
        while (t < 3000) {
            assertNull(dock.step(t, 0.0, z, FACING_MINUS_Z, stillMs = 0))
            t += 20
            z -= 0.02
        }
        assertEquals(DockEvent.FOLLOW, dock.step(t, 0.0, z, FACING_MINUS_Z, stillMs = DockConfig.STILL_MS))
    }

    @Test
    fun closerThanTheMinimumGlides() {
        val dock = placedDock()
        // Standing right behind the dock and facing it: only the distance (0.49 m) calls for a glide.
        assertEquals(DockEvent.FOLLOW, dock.step(0, -0.4950, -0.30, FACING_MINUS_Z))
    }

    @Test
    fun aPinnedDockStaysUntilFiveMetersThenUnpinsItself() {
        val dock = placedDock()
        dock.setPinned(true)
        assertNull(dock.step(0, 4.0, 0.0, FACING_MINUS_Z))
        assertTrue(dock.pinned)
        assertEquals(DockEvent.AUTO_UNPINNED, dock.step(1, 5.1, 0.0, FACING_MINUS_Z, stillMs = 0))
        assertFalse(dock.pinned)
        assertNull(dock.step(2, 5.1, 0.0, FACING_MINUS_Z, stillMs = 0))
        assertEquals(DockEvent.FAR, dock.step(3, 5.1, 0.0, FACING_MINUS_Z))
    }

    @Test
    fun unpinningGlidesAtOnce() {
        val dock = placedDock()
        dock.setPinned(true)
        assertNull(dock.step(0, 4.0, 0.0, FACING_MINUS_Z))
        dock.setPinned(false)
        assertEquals(DockEvent.UNPIN, dock.step(1, 4.0, 0.0, FACING_MINUS_Z, stillMs = 0))
    }

    @Test
    fun resetForgetsTheLastVisit() {
        val dock = placedDock()
        dock.setPinned(true)
        dock.setPinned(false)
        dock.reset()
        assertFalse(dock.pinned)
        assertNull(dock.step(0, 0.0, 0.0, FACING_MINUS_Z))
    }

    @Test
    fun aGlidesTargetIsFixedAtItsStart() {
        val dock = placedDock()
        assertEquals(DockEvent.FOLLOW, dock.step(0, 0.0, 0.0, FACING_PLUS_X))
        val targetX = dock.targetX
        val targetZ = dock.targetZ
        assertTrue(dock.gliding)
        // The user keeps moving during the glide: the target doesn't.
        assertNull(dock.step(100, 3.0, 3.0, FACING_MINUS_Z))
        assertEquals(targetX, dock.targetX, 0.0)
        assertEquals(targetZ, dock.targetZ, 0.0)
        assertNull(dock.step(DockConfig.GLIDE_MS, 3.0, 3.0, FACING_MINUS_Z))
        assertFalse(dock.gliding)
        assertEquals(targetX, dock.x, 0.0)
        assertEquals(targetZ, dock.z, 0.0)
    }

    @Test
    fun aGlideEasesBetweenItsEnds() {
        val dock = placedDock()
        val startX = dock.x
        dock.step(0, 0.0, 0.0, FACING_PLUS_X)
        dock.step(DockConfig.GLIDE_MS / 2, 0.0, 0.0, FACING_PLUS_X)
        assertEquals((startX + dock.targetX) / 2, dock.x, DELTA)
    }

    @Test
    fun reduceMotionJumps() {
        val dock = placedDock()
        assertEquals(DockEvent.FOLLOW, dock.step(0, 0.0, 0.0, FACING_PLUS_X, reduceMotion = true))
        assertFalse(dock.gliding)
        assertEquals(dock.targetX, dock.x, 0.0)
        assertEquals(dock.targetZ, dock.z, 0.0)
    }

    @Test
    fun noGlideWhileTheDockIsBeingPinched() {
        val dock = placedDock()
        assertNull(dock.step(0, 0.0, 0.0, FACING_PLUS_X, busy = true))
        assertEquals(DockEvent.FOLLOW, dock.step(1, 0.0, 0.0, FACING_PLUS_X, busy = false))
    }

    private companion object {
        const val EYE = 1.6
        const val FACING_MINUS_Z = 270.0
        const val FACING_PLUS_X = 0.0
        const val STILL = 10_000L
        const val DELTA = 0.0001
    }
}
