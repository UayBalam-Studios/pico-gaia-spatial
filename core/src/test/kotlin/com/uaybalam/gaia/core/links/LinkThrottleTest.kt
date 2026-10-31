package com.uaybalam.gaia.core.links

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LinkThrottleTest {
    @Test
    fun `ignores a second open within the repeat window`() {
        val throttle = LinkThrottle()
        assertTrue(throttle.tryOpen(10_000))
        assertFalse(throttle.tryOpen(11_499))
    }

    @Test
    fun `allows an open after the repeat window`() {
        val throttle = LinkThrottle()
        assertTrue(throttle.tryOpen(10_000))
        assertTrue(throttle.tryOpen(11_501))
    }

    @Test
    fun `an ignored open doesn't extend the window`() {
        val throttle = LinkThrottle()
        assertTrue(throttle.tryOpen(10_000))
        assertFalse(throttle.tryOpen(11_000))
        assertTrue(throttle.tryOpen(11_501))
    }
}
