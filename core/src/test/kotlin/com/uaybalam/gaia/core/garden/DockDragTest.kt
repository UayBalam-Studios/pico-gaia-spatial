package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.geom.Vec3
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DockDragTest {
    private val eps = 1e-9

    @Test
    fun aRayCarriesTheDockOnItsEnd() {
        val drag = DockDrag()
        // The ray from a hand at the origin, pointing at a spot 0.2 m below the dock's center, 1 m away along −Z.
        drag.begin(PressInput.RAY, 0.0, 0.2, -1.0, Vec3(0.0, 0.0, 0.0), Vec3(0.0, 0.0, -1.0))
        assertTrue(drag.byRay)
        // The ray turns to point along −X: the dock goes there, 1 m out, keeping its 0.2 m offset.
        assertTrue(drag.move(0, 0.0, 0.0, 0.0, Vec3(0.0, 0.0, 0.0), Vec3(-2.0, 0.0, 0.0), 0.0, 0.2, -1.0))
        assertEquals(-1.0, drag.toX, eps)
        assertEquals(0.2, drag.toY, eps)
        assertEquals(0.0, drag.toZ, eps)
        // The hand steps forward with it: the dock moves the same.
        assertTrue(drag.move(16, 0.0, 0.0, 0.0, Vec3(0.0, 0.0, -0.3), Vec3(-1.0, 0.0, 0.0), -1.0, 0.2, 0.0))
        assertEquals(-0.3, drag.toZ, eps)
        assertFalse(drag.end(32))
    }

    @Test
    fun aRayThatMissesTheDockMovesItByTheDeltas() {
        val drag = DockDrag()
        drag.begin(PressInput.RAY, 0.0, 0.0, -1.0, Vec3(0.0, 0.0, 0.0), Vec3(1.0, 0.0, 0.0))
        assertFalse(drag.byRay)
        // No dead zone for a ray.
        assertTrue(drag.move(0, 0.01, 0.0, 0.0, null, null, 0.0, 0.0, -1.0))
        assertEquals(0.01, drag.toX, eps)
        assertEquals(-1.0, drag.toZ, eps)
    }

    @Test
    fun aRayWithNoPoseMovesItByTheDeltas() {
        val drag = DockDrag()
        drag.begin(PressInput.RAY, 0.0, 0.0, -1.0, null, null)
        assertFalse(drag.byRay)
        assertTrue(drag.move(0, 0.0, 0.05, 0.0, null, null, 0.0, 0.0, -1.0))
        assertEquals(0.05, drag.toY, eps)
    }

    @Test
    fun aHandMovesItOneToOneOncePastTheDeadZone() {
        val drag = DockDrag(slopM = 0.02)
        drag.begin(PressInput.GAZE, 0.0, 0.0, -1.0, Vec3(0.0, 0.0, 0.0), Vec3(0.0, 0.0, -1.0))
        assertFalse(drag.byRay)
        assertFalse(drag.move(0, 0.01, 0.0, 0.0, null, null, 0.0, 0.0, -1.0))
        assertTrue(drag.move(11, 0.015, 0.0, 0.0, null, null, 0.0, 0.0, -1.0))
        assertEquals(0.015, drag.toX, eps)
        assertTrue(drag.move(22, 0.1, 0.0, 0.0, null, null, 0.015, 0.0, -1.0))
        assertEquals(0.115, drag.toX, eps)
    }

    @Test
    fun aHandsReleaseLandsWhereTheDockWasAMomentBefore() {
        val drag = DockDrag(slopM = 0.0)
        drag.begin(PressInput.DIRECT, 0.0, 0.0, -1.0, null, null)
        var x = 0.0
        for (i in 1..10) {
            drag.move(i * 20L, 0.01, 0.0, 0.0, null, null, x, 0.0, -1.0)
            x = drag.toX
        }
        // The pinch opens: one last jump of 5 cm, then the release.
        drag.move(220, 0.05, 0.0, 0.0, null, null, x, 0.0, -1.0)
        assertTrue(drag.end(230))
        // 80 ms before 230 ms is 150 ms: the event at 140 ms, the seventh step.
        assertEquals(0.07, drag.toX, eps)
        assertFalse(drag.active)
    }

    @Test
    fun aStillHandsReleaseStaysPut() {
        val drag = DockDrag(slopM = 0.0)
        drag.begin(PressInput.GAZE, 0.0, 0.0, -1.0, null, null)
        drag.move(0, 0.1, 0.0, 0.0, null, null, 0.0, 0.0, -1.0)
        assertFalse(drag.end(500))
        assertEquals(0.1, drag.toX, eps)
    }

    @Test
    fun nothingMovesWithoutADrag() {
        val drag = DockDrag()
        assertFalse(drag.move(0, 1.0, 0.0, 0.0, null, null, 0.0, 0.0, 0.0))
        assertFalse(drag.end(0))
        drag.begin(PressInput.GAZE, 0.0, 0.0, 0.0, null, null)
        drag.cancel()
        assertFalse(drag.active)
        assertFalse(drag.move(0, 1.0, 0.0, 0.0, null, null, 0.0, 0.0, 0.0))
    }
}
