package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.config.StepCardConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StepCardFollowTest {
    private fun placed() = StepCardFollow().apply { update(0, 0.0, EYE, 0.0, FACING_MINUS_Z) }

    @Test
    fun `it starts in front of the head, a little above the eyes, facing it`() {
        val card = StepCardFollow()
        assertTrue(card.update(0, 0.0, EYE, 0.0, FACING_MINUS_Z))
        assertEquals(0.0, card.x, EPS)
        assertEquals(-StepCardConfig.DIST_M, card.z, EPS)
        assertEquals(EYE + StepCardConfig.LIFT_M, card.y, EPS)
        // Local +Z, (−sin yaw, cos yaw), points back at the head.
        assertEquals(1.0, Math.cos(Math.toRadians(card.yawDeg)), EPS)
    }

    @Test
    fun `it stays while the user looks around and taps nearby`() {
        val card = placed()
        assertFalse(card.update(100, 0.0, EYE, 0.0, FACING_MINUS_Z + 40.0))
        assertFalse(card.update(5000, 0.3, EYE, 0.2, FACING_MINUS_Z - 30.0))
        assertEquals(-StepCardConfig.DIST_M, card.z, EPS)
    }

    @Test
    fun `a glance away doesn't move it`() {
        val card = placed()
        assertFalse(card.update(100, 0.0, EYE, 0.0, 90.0))
        assertFalse(card.update(100 + StepCardConfig.AWAY_MS - 1, 0.0, EYE, 0.0, 90.0))
        assertFalse(card.update(100 + StepCardConfig.AWAY_MS, 0.0, EYE, 0.0, FACING_MINUS_Z))
        assertFalse(card.update(100 + 3 * StepCardConfig.AWAY_MS, 0.0, EYE, 0.0, 90.0))
        assertEquals(-StepCardConfig.DIST_M, card.z, EPS)
    }

    @Test
    fun `turned away long enough, it comes back in front`() {
        val card = placed()
        assertFalse(card.update(100, 0.0, EYE, 0.0, 90.0))
        assertTrue(card.update(100 + StepCardConfig.AWAY_MS, 0.0, EYE, 0.0, 90.0))
        assertEquals(StepCardConfig.DIST_M, card.z, EPS)
        assertEquals(0.0, card.x, EPS)
    }

    @Test
    fun `walking away from it brings it along once the user has been away long enough`() {
        val card = placed()
        assertFalse(card.update(100, 0.0, EYE, 3.0, FACING_MINUS_Z))
        assertTrue(card.update(100 + StepCardConfig.AWAY_MS, 0.0, EYE, 3.0, FACING_MINUS_Z))
        assertEquals(3.0 - StepCardConfig.DIST_M, card.z, EPS)
    }

    @Test
    fun `reset starts it in front again`() {
        val card = placed()
        card.reset()
        assertFalse(card.placed)
        assertTrue(card.update(0, 5.0, EYE, 0.0, 0.0))
        assertEquals(5.0 + StepCardConfig.DIST_M, card.x, EPS)
    }

    private companion object {
        const val EYE = 1.6
        const val FACING_MINUS_Z = 270.0
        const val EPS = 1e-9
    }
}
