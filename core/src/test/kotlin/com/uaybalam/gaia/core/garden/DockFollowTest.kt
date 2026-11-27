package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.config.DockConfig
import kotlin.math.abs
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
        follow: Boolean = true,
    ) = update(nowMs, x, EYE, z, heading, stillMs, busy, reduceMotion, follow)

    /** Runs frames 11 ms apart from [fromMs] for [ms], with the head still at ([x], [z]). */
    private fun DockFollow.run(fromMs: Long, ms: Long, x: Double, z: Double, heading: Double, follow: Boolean) {
        var t = fromMs
        while (t <= fromMs + ms) {
            step(t, x, z, heading, follow = follow)
            t += FRAME_MS
        }
    }

    @Test
    fun withoutFollowItStaysWhereItIsWhateverTheUserDoes() {
        val dock = placedDock()
        val x = dock.x
        val z = dock.z
        assertNull(dock.step(0, 0.0, 0.0, FACING_PLUS_X, follow = false))
        dock.run(0, 3000, 20.0, -20.0, FACING_PLUS_X, follow = false)
        assertEquals(x, dock.x, DELTA)
        assertEquals(z, dock.z, DELTA)
        assertFalse(dock.gliding)
    }

    @Test
    fun withoutFollowAFarAwayPinnedDockStaysPinnedWhereItIs() {
        val dock = placedDock()
        dock.setPinned(true)
        val x = dock.x
        dock.run(0, 3000, 0.0, -30.0, FACING_MINUS_Z, follow = false)
        assertTrue(dock.pinned)
        assertEquals(x, dock.x, DELTA)
    }

    @Test
    fun bringHereGlidesToTheFrontLeftOnceAndStays() {
        val dock = placedDock()
        assertEquals(DockEvent.CALL, dock.bringHere(10.0, EYE, 0.0, FACING_MINUS_Z, reduceMotion = false))
        assertTrue(dock.gliding)
        assertEquals(10.0 - 0.4950, dock.targetX, DELTA)
        dock.run(0, 3000, 10.0, 0.0, FACING_MINUS_Z, follow = false)
        assertFalse(dock.gliding)
        assertEquals(10.0 - 0.4950, dock.x, DELTA)
        assertEquals(-0.4950, dock.z, DELTA)
        // The user walks off afterwards: it stays.
        dock.run(3100, 2000, 15.0, 5.0, FACING_PLUS_X, follow = false)
        assertEquals(10.0 - 0.4950, dock.x, DELTA)
    }

    @Test
    fun bringHereWithReduceMotionJumps() {
        val dock = placedDock()
        dock.bringHere(0.0, EYE, 5.0, FACING_MINUS_Z, reduceMotion = true)
        assertFalse(dock.gliding)
        assertEquals(5.0 - 0.4950, dock.z, DELTA)
    }

    @Test
    fun bringHereDuringADragLeavesTheDragAlone() {
        val dock = placedDock()
        dock.beginDrag()
        assertNull(dock.bringHere(5.0, EYE, 0.0, FACING_MINUS_Z, reduceMotion = false))
        assertTrue(dock.dragging)
    }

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

    /** Frames every [stepMs] from [fromMs] to [toMs] with the head held still at ([x], [z]) facing [heading]. Returns the last time. */
    private fun DockFollow.frames(fromMs: Long, toMs: Long, x: Double, z: Double, heading: Double, stepMs: Long = 16): Long {
        var t = fromMs
        while (t <= toMs) {
            step(t, x, z, heading)
            t += stepMs
        }
        return t - stepMs
    }

    @Test
    fun aGlideEasesInAndSettlesInAboutASecond() {
        val dock = placedDock()
        val startX = dock.x
        assertEquals(DockEvent.FOLLOW, dock.step(0, 0.0, 0.0, FACING_PLUS_X))
        val end = DockFollow().apply { place(0.0, EYE, 0.0, FACING_PLUS_X) }
        val distance = abs(end.x - startX)
        dock.frames(16, 48, 0.0, 0.0, FACING_PLUS_X)
        // A spring from rest: it has started, gently.
        val moved = abs(dock.x - startX)
        assertTrue(moved > 0.0)
        assertTrue("moved $moved of $distance in 48 ms", moved < 0.10 * distance)
        dock.frames(64, 1500, 0.0, 0.0, FACING_PLUS_X)
        assertFalse(dock.gliding)
        assertEquals(end.x, dock.x, 0.01)
        assertEquals(end.z, dock.z, 0.01)
    }

    @Test
    fun aGlideKeepsAimingWhereTheUserIs() {
        val dock = placedDock()
        assertEquals(DockEvent.FOLLOW, dock.step(0, 0.0, 0.0, FACING_PLUS_X))
        // The user steps a meter on mid-glide: the dock ends beside where they are now.
        dock.frames(16, 200, 0.0, 0.0, FACING_PLUS_X)
        dock.frames(216, 3000, 1.0, 0.0, FACING_PLUS_X)
        assertFalse(dock.gliding)
        val expected = DockFollow().apply { place(1.0, EYE, 0.0, FACING_PLUS_X) }
        assertEquals(expected.x, dock.x, 0.01)
        assertEquals(expected.z, dock.z, 0.01)
    }

    @Test
    fun aGlideSettlesTheSameAtTwoFramesASecond() {
        val dock = placedDock()
        dock.step(0, 0.0, 0.0, FACING_PLUS_X)
        // The emulator covered drops to about 2 fps: the spring stays stable and still arrives.
        dock.frames(500, 6000, 0.0, 0.0, FACING_PLUS_X, stepMs = 500)
        assertFalse(dock.gliding)
        val expected = DockFollow().apply { place(0.0, EYE, 0.0, FACING_PLUS_X) }
        assertEquals(expected.x, dock.x, 0.01)
        assertEquals(expected.z, dock.z, 0.01)
    }

    @Test
    fun aGlanceDoesNotShiftTheSpot() {
        val dock = placedDock()
        dock.step(0, 0.0, 0.0, FACING_PLUS_X)
        dock.frames(16, 3000, 0.0, 0.0, FACING_PLUS_X)
        assertFalse(dock.gliding)
        val settledX = dock.x
        // A 60 ms glance 30° aside, then back: under the follow angle, so no glide, and nothing moves.
        dock.frames(3016, 3076, 0.0, 0.0, FACING_PLUS_X + 30.0)
        dock.frames(3092, 4500, 0.0, 0.0, FACING_PLUS_X)
        assertFalse(dock.gliding)
        assertEquals(settledX, dock.x, 0.0)
    }

    @Test
    fun faceMeTurnsItWhereItIs() {
        val dock = placedDock()
        // The user walks 2 m to the side without the dock following (it's pinned): it no longer faces them.
        dock.setPinned(true)
        val (x0, z0) = dock.x to dock.z
        assertEquals(DockEvent.FACE, dock.faceHead(2.0, 0.0, reduceMotion = false))
        dock.frames(0, 2500, 2.0, 0.0, FACING_MINUS_Z)
        assertFalse(dock.gliding)
        assertEquals(x0, dock.x, 1e-9)
        assertEquals(z0, dock.z, 1e-9)
        assertTrue("still pinned", dock.pinned)
        // Its local +Z points at the head now.
        val yaw = Math.toRadians(dock.yawDeg)
        val toHead = Math.toDegrees(Math.atan2(2.0 - dock.x, 0.0 - dock.z))
        assertEquals(toHead, Math.toDegrees(Math.atan2(-Math.sin(yaw), Math.cos(yaw))), 0.6)
    }

    @Test
    fun faceMeJumpsWithReduceMotion() {
        val dock = placedDock()
        dock.faceHead(2.0, 0.0, reduceMotion = true)
        assertFalse(dock.gliding)
        assertEquals(dock.targetYawDeg, dock.yawDeg, 0.0)
    }

    @Test
    fun aDraggedDockGoesWhereItIsTakenFacesTheHeadAndStaysPinned() {
        val dock = placedDock()
        dock.beginDrag()
        assertTrue(dock.dragging)
        dock.dragTo(1.0, 1.3, -1.0, 0.0, EYE, 0.0)
        assertEquals(1.0, dock.x, 1e-9)
        assertEquals(1.3, dock.y, 1e-9)
        assertEquals(-1.0, dock.z, 1e-9)
        // Facing the head from (1, −1): local +Z is (−sin yaw, cos yaw) = (−0.707, 0.707).
        val yaw = Math.toRadians(dock.yawDeg)
        assertEquals(-0.7071, -Math.sin(yaw), DELTA)
        assertEquals(0.7071, Math.cos(yaw), DELTA)
        // No follow while it's held, even far off the heading.
        assertNull(dock.step(0, 0.0, 0.0, FACING_PLUS_X))
        assertEquals(DockEvent.DRAG, dock.endDrag())
        assertTrue(dock.pinned)
        assertNull(dock.step(16, 0.0, 0.0, FACING_PLUS_X))
        assertEquals(1.0, dock.x, 1e-9)
    }

    @Test
    fun aDragKeepsTheDockWithinReach() {
        val dock = placedDock()
        dock.beginDrag()
        dock.dragTo(0.0, EYE, -10.0, 0.0, EYE, 0.0)
        assertEquals(-DockConfig.DRAG_MAX_M, dock.z, 1e-9)
        dock.dragTo(0.0, EYE, -0.1, 0.0, EYE, 0.0)
        assertEquals(-DockConfig.DRAG_MIN_M, dock.z, 1e-9)
    }

    @Test
    fun withoutAHeadPoseAGlideFinishesWhereItWasGoing() {
        val dock = placedDock()
        dock.step(0, 0.0, 0.0, FACING_PLUS_X)
        dock.frames(16, 3000, 0.0, 0.0, FACING_PLUS_X)
        // The user walks 2 m: a new glide starts; then the head pose goes away mid-glide.
        assertEquals(DockEvent.FOLLOW, dock.step(3016, 2.0, 0.0, FACING_PLUS_X))
        dock.frames(3032, 3300, 2.0, 0.0, FACING_PLUS_X)
        assertTrue(dock.gliding)
        val target = dock.targetX to dock.targetZ
        var t = 3316L
        while (t < 6000) {
            dock.hold(t)
            t += 16
        }
        assertFalse(dock.gliding)
        assertEquals(target.first, dock.x, 1e-9)
        assertEquals(target.second, dock.z, 1e-9)
    }

    @Test
    fun unpinningADraggedDockBringsItBack() {
        val dock = placedDock()
        dock.beginDrag()
        dock.dragTo(1.5, 1.3, -1.5, 0.0, EYE, 0.0)
        dock.endDrag()
        dock.setPinned(false)
        assertEquals(DockEvent.UNPIN, dock.step(0, 0.0, 0.0, FACING_MINUS_Z, stillMs = 0))
        dock.frames(16, 2000, 0.0, 0.0, FACING_MINUS_Z)
        val home = DockFollow().apply { place(0.0, EYE, 0.0, FACING_MINUS_Z) }
        assertEquals(home.x, dock.x, 0.01)
        assertEquals(home.z, dock.z, 0.01)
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
        const val FRAME_MS = 11L
        const val FACING_MINUS_Z = 270.0
        const val FACING_PLUS_X = 0.0
        const val STILL = 10_000L
        const val DELTA = 0.0001
    }
}
