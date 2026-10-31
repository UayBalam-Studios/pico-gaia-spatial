package com.uaybalam.gaia.core.garden

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecenterDetectorTest {
    @Test
    fun aQuickJumpIsDetected() {
        val detector = RecenterDetector()
        assertFalse(detector.update(0, 0.0, 1.6, 0.0, 270.0))
        assertTrue(detector.update(20, 0.8, 1.6, 0.0, 270.0))
        assertEquals(0.8, detector.dposM, DELTA)
    }

    @Test
    fun walkingTheSameDistanceIsNot() {
        val detector = RecenterDetector()
        var t = 0L
        var x = 0.0
        while (t <= 1000) {
            assertFalse(detector.update(t, x, 1.6, 0.0, 270.0))
            t += 20
            x += 0.016
        }
    }

    @Test
    fun aJumpAcrossALongGapIsNot() {
        val detector = RecenterDetector()
        detector.update(0, 0.0, 1.6, 0.0, 270.0)
        assertFalse(detector.update(1000, 0.8, 1.6, 0.0, 270.0))
    }

    @Test
    fun aQuickFiftyDegreeTurnIsDetected() {
        val detector = RecenterDetector()
        detector.update(0, 0.0, 1.6, 0.0, 350.0)
        assertTrue(detector.update(20, 0.0, 1.6, 0.0, 40.0))
        assertEquals(50.0, detector.dyawDeg, DELTA)
    }

    @Test
    fun aQuickFortyDegreeTurnIsNot() {
        val detector = RecenterDetector()
        detector.update(0, 0.0, 1.6, 0.0, 270.0)
        assertFalse(detector.update(20, 0.0, 1.6, 0.0, 310.0))
    }

    @Test
    fun theDebugJumpReportsItsSize() {
        val detector = RecenterDetector()
        detector.update(0, 10.0, 1.6, 0.0, 270.0)
        assertTrue(detector.update(20, 11.0, 1.6, 0.0, 300.0))
        assertEquals(1.0, detector.dposM, DELTA)
        assertEquals(30.0, detector.dyawDeg, DELTA)
    }

    @Test
    fun resetForgetsTheLastSample() {
        val detector = RecenterDetector()
        detector.update(0, 0.0, 1.6, 0.0, 270.0)
        detector.reset()
        assertFalse(detector.update(20, 5.0, 1.6, 0.0, 270.0))
    }

    private companion object {
        const val DELTA = 1e-9
    }
}
