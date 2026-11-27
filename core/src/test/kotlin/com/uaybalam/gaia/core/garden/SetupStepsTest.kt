package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.TestFixtures
import com.uaybalam.gaia.core.garden.SetupStepKind.CORNER_1
import com.uaybalam.gaia.core.garden.SetupStepKind.CORNER_2
import com.uaybalam.gaia.core.garden.SetupStepKind.FINDING
import com.uaybalam.gaia.core.garden.SetupStepKind.FIRST_SPOT
import com.uaybalam.gaia.core.garden.SetupStepKind.GROUND
import com.uaybalam.gaia.core.garden.SetupStepKind.MARKER_A
import com.uaybalam.gaia.core.garden.SetupStepKind.MARKER_B
import com.uaybalam.gaia.core.garden.SetupStepKind.NAMES
import com.uaybalam.gaia.core.garden.SetupStepKind.SECOND_SPOT
import com.uaybalam.gaia.core.garden.SetupStepKind.SIDE
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.plan.PlanAction
import com.uaybalam.gaia.core.plan.PlanReducer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SetupStepsTest {
    private val ctx = TestFixtures.context()
    private val empty = TestFixtures.plan()
    private val marked = PlanReducer.reduce(empty, PlanAction.SetMarkers(Vec2.ZERO, "Post", Vec2(6.0, 0.0), "Gate"), ctx).plan
    private val plotted = PlanReducer.reduce(empty, PlanAction.SetRect(12.0, 8.0), ctx).plan

    @Test
    fun `a first visit to a new plan has four steps, the ground check first`() {
        val ground = SetupSteps.of(AlignState(step = AlignStep.GroundCheck), empty)
        assertEquals(SetupProgress(listOf(GROUND, FIRST_SPOT, SECOND_SPOT, NAMES), 0), ground)
        assertEquals(1, SetupSteps.of(AlignState(step = AlignStep.PinchA(PinchPurpose.NEW_MARKERS)), empty)!!.current)
        assertEquals(2, SetupSteps.of(AlignState(step = AlignStep.PinchB(PinchPurpose.NEW_MARKERS)), empty)!!.current)
        assertEquals(3, SetupSteps.of(AlignState(step = AlignStep.Labels(MarkerId.B)), empty)!!.current)
    }

    @Test
    fun `a return visit finds markers A and B after the ground check`() {
        assertEquals(SetupProgress(listOf(GROUND, MARKER_A, MARKER_B), 0), SetupSteps.of(AlignState(step = AlignStep.GroundCheck), marked))
        assertEquals(
            SetupProgress(listOf(GROUND, MARKER_A, MARKER_B), 2),
            SetupSteps.of(AlignState(step = AlignStep.PinchB(PinchPurpose.MARKERS)), marked),
        )
    }

    @Test
    fun `a typed plot is placed by two corners, with a side step when they disagree`() {
        assertEquals(SetupProgress(listOf(GROUND, CORNER_1, CORNER_2), 0), SetupSteps.of(AlignState(step = AlignStep.GroundCheck), plotted))
        assertEquals(SetupProgress(listOf(GROUND, CORNER_1, CORNER_2, SIDE), 3), SetupSteps.of(AlignState(step = AlignStep.SideOffer), plotted))
    }

    @Test
    fun `steps begun from an aligned plan skip the ground check`() {
        val realign = AlignState(step = AlignStep.PinchA(PinchPurpose.MARKERS), fromAligned = true)
        assertEquals(SetupProgress(listOf(MARKER_A, MARKER_B), 0), SetupSteps.of(realign, marked))
        val change = AlignState(step = AlignStep.Labels(MarkerId.A), fromAligned = true)
        assertEquals(SetupProgress(listOf(FIRST_SPOT, SECOND_SPOT, NAMES), 2), SetupSteps.of(change, marked))
        val ground = AlignState(step = AlignStep.GroundCheck, groundCheckFromAligned = true)
        assertEquals(SetupProgress(listOf(GROUND), 0), SetupSteps.of(ground, marked))
    }

    @Test
    fun `finding the anchors is a step of its own, and aligned is none`() {
        assertEquals(SetupProgress(listOf(FINDING), 0), SetupSteps.of(AlignState(step = AlignStep.LoadingAnchors), marked))
        assertNull(SetupSteps.of(AlignState(step = AlignStep.Aligned), marked))
        assertNull(SetupSteps.of(AlignState(), marked))
    }
}
