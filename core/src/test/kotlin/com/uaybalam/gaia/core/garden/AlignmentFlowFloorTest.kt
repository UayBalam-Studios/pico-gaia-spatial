package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.TestFixtures
import com.uaybalam.gaia.core.config.GroundConfig
import com.uaybalam.gaia.core.plan.Plan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The floor under the head (the headset, 2026-11-24): the Stage's origin came at head height once, the floor plane sat above the
 * dock, and the dock took no pinch or trigger.
 */
class AlignmentFlowFloorTest {
    private val plan: Plan = TestFixtures.plan()
    private var state = AlignState()
    private var last = AlignResult(state)

    private fun send(event: AlignEvent): AlignResult {
        last = AlignmentFlow.reduce(state, event, plan, NOW)
        state = last.state
        return last
    }

    @Test
    fun `a head below the origin moves the floor under it`() {
        send(AlignEvent.Start())
        assertEquals(AlignStep.GroundCheck, state.step)
        // The headset's reading: the head 0.22 m below the origin.
        send(AlignEvent.HeadHeight(-0.22))
        assertEquals(-0.22 - GroundConfig.ASSUMED_EYE_M, state.groundY, EPS)
        assertEquals(state.groundY, state.groundBase, EPS)
        assertEquals("EVT ground_set y=-1.82 source=head eye=-0.22", last.events.single().toString())
        // The ground check still runs, from the new floor.
        assertEquals(AlignStep.GroundCheck, state.step)
    }

    @Test
    fun `a head a plausible height above the origin keeps the system's floor`() {
        send(AlignEvent.Start())
        for (eye in listOf(1.0, 1.15, 1.65, 2.4)) {
            val before = state
            assertSame(before, send(AlignEvent.HeadHeight(eye)).state)
            assertTrue(last.events.isEmpty())
        }
        assertEquals(0.0, state.groundY, 0.0)
    }

    @Test
    fun `a head far above the origin moves the floor up to it`() {
        send(AlignEvent.Start())
        send(AlignEvent.HeadHeight(3.10))
        assertEquals(1.50, state.groundY, EPS)
    }

    @Test
    fun `the ground check moves the floor around the new one, not the origin`() {
        send(AlignEvent.Start())
        send(AlignEvent.HeadHeight(-0.22))
        val base = state.groundY
        repeat(40) { send(AlignEvent.GroundDown) }
        assertEquals(base - GroundConfig.CHECK_MAX_M, state.groundY, EPS)
        repeat(60) { send(AlignEvent.GroundUp) }
        assertEquals(base + GroundConfig.CHECK_MAX_M, state.groundY, EPS)
    }

    @Test
    fun `a new visit's start keeps the floor it found`() {
        send(AlignEvent.Start())
        send(AlignEvent.HeadHeight(-0.22))
        val floor = state.groundY
        send(AlignEvent.Start())
        assertEquals(floor, state.groundY, EPS)
        assertEquals(floor, state.groundBase, EPS)
    }

    @Test
    fun `an alignment from anchors keeps the anchors' floor`() {
        for (source in listOf(AlignSource.ANCHORS, AlignSource.ANCHOR_ONE)) {
            val anchored = AlignState(step = AlignStep.Aligned, source = source, groundY = 0.0)
            assertSame(anchored, AlignmentFlow.reduce(anchored, AlignEvent.HeadHeight(-0.22), plan, NOW).state)
        }
    }

    private companion object {
        const val NOW = 5000L
        const val EPS = 1e-9
    }
}
