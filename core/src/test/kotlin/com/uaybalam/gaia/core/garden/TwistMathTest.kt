package com.uaybalam.gaia.core.garden

import org.junit.Assert.assertEquals
import org.junit.Test

class TwistMathTest {
    @Test
    fun `a turn about the vertical is the yaw delta, with the sign`() {
        assertEquals(12.0, TwistMath.yawDelta(12.0, 0.0, 1.0, 0.0, 1.0), 1e-9)
        assertEquals(-12.0, TwistMath.yawDelta(12.0, 0.0, -1.0, 0.0, 1.0), 1e-9)
        assertEquals(-12.0, TwistMath.yawDelta(12.0, 0.0, 1.0, 0.0, -1.0), 1e-9)
    }

    @Test
    fun `a tilted axis counts its vertical part only`() {
        assertEquals(6.0, TwistMath.yawDelta(12.0, 0.0, 0.5, Math.sqrt(0.75), 1.0), 1e-9)
        assertEquals(0.0, TwistMath.yawDelta(12.0, 1.0, 0.0, 0.0, 1.0), 1e-9)
    }

    @Test
    fun `no axis or no angle is no turn`() {
        assertEquals(0.0, TwistMath.yawDelta(12.0, 0.0, 0.0, 0.0, 1.0), 0.0)
        assertEquals(0.0, TwistMath.yawDelta(Double.NaN, 0.0, 1.0, 0.0, 1.0), 0.0)
    }
}
