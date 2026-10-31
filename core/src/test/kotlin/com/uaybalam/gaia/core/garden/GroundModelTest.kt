package com.uaybalam.gaia.core.garden

import org.junit.Assert.assertEquals
import org.junit.Test

class GroundModelTest {
    @Test
    fun threeStepsUpIsSixCentimeters() {
        var offset = 0.0
        repeat(3) { offset = GroundModel.raised(offset) }
        assertEquals(0.06, offset, 0.0)
    }

    @Test
    fun twentyFiveStepsReachTheLimitExactly() {
        var offset = 0.0
        repeat(25) { offset = GroundModel.raised(offset) }
        assertEquals(0.50, offset, 0.0)
    }

    @Test
    fun theLimitsHold() {
        var offset = 0.50
        offset = GroundModel.raised(offset)
        assertEquals(0.50, offset, 0.0)
        offset = -0.50
        offset = GroundModel.lowered(offset)
        assertEquals(-0.50, offset, 0.0)
    }

    @Test
    fun upAndDownReturnToZero() {
        assertEquals(0.0, GroundModel.lowered(GroundModel.raised(0.0)), 0.0)
    }
}
