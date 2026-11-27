package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.TestFixtures
import com.uaybalam.gaia.core.config.AlignConfig
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.plan.PlacedItem
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.plan.PlanAction
import com.uaybalam.gaia.core.plan.PlanReducer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AlignmentFlowStartTest {
    private val ctx = TestFixtures.context()
    private var plan: Plan = TestFixtures.plan()
    private var state = AlignState()
    private var last = AlignResult(state)

    /** Runs an event and applies its plan actions, as `GardenSession` does. */
    private fun send(event: AlignEvent): AlignResult {
        val result = AlignmentFlow.reduce(state, event, plan, NOW)
        state = result.state
        for (action in result.actions) plan = PlanReducer.reduce(plan, action, ctx).plan
        last = result
        return result
    }

    private fun pinch(x: Double, z: Double, userX: Double = x, userZ: Double = z) =
        send(AlignEvent.Pinch(Vec2(x, z), Vec2(userX, userZ)))

    private fun startToNewMarkers() {
        send(AlignEvent.Start())
        assertEquals(AlignStep.GroundCheck, state.step)
        send(AlignEvent.GroundOk)
    }

    private fun assertTransform(psi: Double, tx: Double, tz: Double) {
        val t = assertNotNull(state.transform).let { state.transform!! }
        assertEquals(psi, t.psiDeg, EPS)
        assertEquals(tx, t.tx, EPS)
        assertEquals(tz, t.tz, EPS)
    }

    @Test
    fun `a new plan aligns at the start and asks for markers`() {
        startToNewMarkers()
        assertEquals(AlignSource.START, state.source)
        assertTransform(0.0, 0.0, 0.0)
        assertEquals(AlignStep.PinchA(PinchPurpose.NEW_MARKERS), state.step)
        assertEquals("start", AlignmentFlow.reduce(AlignState(), AlignEvent.Start(), plan, NOW).events[0]["from"])
        assertEquals(listOf("align_done", "align_step"), last.events.map { it.name })
        assertEquals(NOW, plan.site.lastAlignedAtMs)
    }

    @Test
    fun `markers too close stay on the second pinch`() {
        startToNewMarkers()
        pinch(0.0, -1.0, 0.0, 0.0)
        assertEquals(AlignStep.PinchB(PinchPurpose.NEW_MARKERS), state.step)
        pinch(0.0, -3.5, 0.0, -3.0)
        assertEquals(listOf(AlignNotice.MARKERS_CLOSE), last.notices)
        assertEquals(AlignStep.PinchB(PinchPurpose.NEW_MARKERS), state.step)
    }

    @Test
    fun `markers too far stay on the second pinch`() {
        startToNewMarkers()
        pinch(0.0, 0.0)
        pinch(61.0, 0.0)
        assertEquals(listOf(AlignNotice.MARKERS_FAR), last.notices)
        assertEquals(AlignStep.PinchB(PinchPurpose.NEW_MARKERS), state.step)
    }

    @Test
    fun `new markers rebase an empty plan onto A and B`() {
        startToNewMarkers()
        pinch(0.0, -1.0, 0.0, 0.0)
        pinch(6.0, -1.0, 5.0, -0.5)
        assertEquals(listOf(AlignNotice.MARKERS_SHORT), last.notices)
        assertEquals(AlignStep.Labels(MarkerId.A), state.step)
        assertFalse(AlignmentFlow.canEdit(state, plan))
        send(AlignEvent.Label(MarkerId.A, "Gate post"))
        assertEquals(AlignStep.Labels(MarkerId.B), state.step)
        send(AlignEvent.Label(MarkerId.B, "Shed corner"))
        assertEquals(AlignStep.Aligned, state.step)
        assertTransform(0.0, 0.0, -1.0)
        assertEquals(AlignSource.START, state.source)
        val a = plan.site.marker(MarkerId.A)!!
        val b = plan.site.marker(MarkerId.B)!!
        assertEquals(Vec2.ZERO, Vec2(a.x, a.z))
        assertEquals(6.0, b.x, EPS)
        assertEquals(0.0, b.z, EPS)
        assertEquals("Gate post", a.label)
        assertEquals("Shed corner", b.label)
        assertEquals("align_done", last.events[0].name)
        assertEquals(-1.0, last.events[0]["tz"])
        assertTrue(AlignmentFlow.canEdit(state, plan))
    }

    @Test
    fun `a far pair turns the rebased frame toward B`() {
        startToNewMarkers()
        pinch(2.0, 3.0)
        pinch(2.0, 13.0)
        assertTrue(last.notices.isEmpty())
        send(AlignEvent.Label(MarkerId.A, "Gate"))
        send(AlignEvent.Label(MarkerId.B, "Tree"))
        assertTransform(90.0, 2.0, 3.0)
        assertEquals(10.0, plan.site.marker(MarkerId.B)!!.x, EPS)
    }

    @Test
    fun `a plan that has an item isn't rebased`() {
        plan = plan.copy(items = listOf(PlacedItem("i_1", "bed", 1.0, 1.0, 0.0)))
        startToNewMarkers()
        pinch(0.0, -1.0, 0.0, 0.0)
        pinch(6.0, -1.0, 5.0, -0.5)
        send(AlignEvent.Label(MarkerId.A, "Gate"))
        send(AlignEvent.Label(MarkerId.B, "Tree"))
        assertTransform(0.0, 0.0, 0.0)
        val a = plan.site.marker(MarkerId.A)!!
        assertEquals(-1.0, a.z, EPS)
        assertEquals(6.0, plan.site.marker(MarkerId.B)!!.x, EPS)
    }

    @Test
    fun `a spot a few meters away needs no walking`() {
        startToNewMarkers()
        pinch(0.0, -2.5, 0.0, 0.0)
        assertEquals(AlignStep.PinchB(PinchPurpose.NEW_MARKERS), state.step)
    }

    @Test
    fun `without a head pose the distance gate is off`() {
        startToNewMarkers()
        send(AlignEvent.Pinch(Vec2(0.0, -30.0), null))
        assertEquals(AlignStep.PinchB(PinchPurpose.NEW_MARKERS), state.step)
    }

    private fun markedPlan(): Plan =
        PlanReducer.reduce(plan, PlanAction.SetMarkers(Vec2.ZERO, "Gate", Vec2(6.0, 0.0), "Tree"), ctx).plan

    @Test
    fun `re-entry pinches the markers`() {
        plan = markedPlan()
        send(AlignEvent.Start())
        assertEquals("markers", AlignmentFlow.reduce(AlignState(), AlignEvent.Start(), plan, NOW).events[0]["from"])
        send(AlignEvent.GroundOk)
        assertEquals(AlignStep.PinchA(PinchPurpose.MARKERS), state.step)
        assertEquals(null, state.transform)
        pinch(0.0, -1.0, 0.0, 0.0)
        pinch(6.0, -1.0, 5.0, -0.5)
        assertEquals(AlignStep.Aligned, state.step)
        assertEquals(AlignSource.MARKERS, state.source)
        assertTransform(0.0, 0.0, -1.0)
        assertEquals(0.0, state.residualM, EPS)
        assertTrue(AlignmentFlow.canEdit(state, plan))
    }

    @Test
    fun `a long pinch is used, with a notice and the residual logged first`() {
        plan = markedPlan()
        send(AlignEvent.Start())
        send(AlignEvent.GroundOk)
        pinch(0.0, -1.0, 0.0, 0.0)
        pinch(6.3, -1.0, 6.0, -1.0)
        assertEquals(AlignStep.Aligned, state.step)
        assertEquals(0.30, state.residualM, EPS)
        assertEquals("align_residual_high", last.events[0].name)
        assertEquals(0.30, last.events[0]["residual"] as Double, EPS)
        assertEquals("align_done", last.events[1].name)
        assertEquals(listOf(AlignNotice.MARKERS_OFF), last.notices)
        assertTrue(AlignmentFlow.canEdit(state, plan))
    }

    @Test
    fun `a pinch far off the markers starts again at marker A`() {
        plan = markedPlan()
        send(AlignEvent.Start())
        send(AlignEvent.GroundOk)
        pinch(0.0, -1.0, 0.0, 0.0)
        pinch(8.0, -1.0, 6.0, -1.0)
        assertEquals(AlignStep.PinchA(PinchPurpose.MARKERS), state.step)
        assertEquals(null, state.a)
        assertEquals(null, state.transform)
        assertEquals(listOf(AlignNotice.MARKERS_RETRY), last.notices)
        assertFalse(AlignmentFlow.canEdit(state, plan))
        pinch(0.0, -1.0, 0.0, 0.0)
        pinch(6.0, -1.0, 6.0, -1.0)
        assertEquals(AlignStep.Aligned, state.step)
    }

    @Test
    fun `here uses the user's feet with no gate`() {
        startToNewMarkers()
        send(AlignEvent.Here(Vec2(1.0, 1.0)))
        assertEquals(Vec2(1.0, 1.0), state.a)
    }

    @Test
    fun `back steps through the marker steps`() {
        startToNewMarkers()
        pinch(0.0, 0.0)
        send(AlignEvent.Back)
        assertEquals(AlignStep.PinchA(PinchPurpose.NEW_MARKERS), state.step)
        assertEquals(null, state.a)
        send(AlignEvent.Back)
        assertEquals(AlignStep.GroundCheck, state.step)
        send(AlignEvent.GroundOk)
        pinch(0.0, 0.0)
        pinch(5.0, 0.0)
        send(AlignEvent.Label(MarkerId.A, "Gate"))
        send(AlignEvent.Back)
        assertEquals(AlignStep.Labels(MarkerId.A), state.step)
        send(AlignEvent.Back)
        assertEquals(AlignStep.PinchB(PinchPurpose.NEW_MARKERS), state.step)
    }

    @Test
    fun `the ground check moves the alignment and returns to it`() {
        plan = markedPlan()
        send(AlignEvent.Start())
        send(AlignEvent.GroundUp)
        assertEquals(0.02, state.groundY, EPS)
        send(AlignEvent.GroundOk)
        pinch(0.0, -1.0, 0.0, 0.0)
        pinch(6.0, -1.0, 5.0, -0.5)
        assertEquals(0.02, state.transform!!.groundY, EPS)

        send(AlignEvent.GroundCheckAgain)
        assertEquals(AlignStep.GroundCheck, state.step)
        assertFalse(AlignmentFlow.canEdit(state, plan))
        send(AlignEvent.GroundUp)
        assertEquals(0.04, state.transform!!.groundY, EPS)
        send(AlignEvent.GroundOk)
        assertEquals(AlignStep.Aligned, state.step)
    }

    private fun aim(x: Double, z: Double, userX: Double = 0.0, userZ: Double = 0.0) =
        send(AlignEvent.Pinch(Vec2(x, z), Vec2(userX, userZ)))

    @Test
    fun `a controller ray sets both new markers without walking`() {
        startToNewMarkers()
        aim(0.0, -5.0)
        assertEquals(AlignStep.PinchB(PinchPurpose.NEW_MARKERS), state.step)
        aim(8.0, -5.0)
        assertEquals(AlignStep.Labels(MarkerId.A), state.step)
        assertEquals(listOf(AlignNotice.MARKERS_SHORT), last.notices)
        send(AlignEvent.Label(MarkerId.A, "Gate"))
        send(AlignEvent.Label(MarkerId.B, "Tree"))
        assertEquals(AlignStep.Aligned, state.step)
        assertEquals(8.0, plan.site.marker(MarkerId.B)!!.x, EPS)
        assertTransform(0.0, 0.0, -5.0)
        assertTrue(AlignmentFlow.canEdit(state, plan))
    }

    @Test
    fun `a ray reaches as far as its limit and no farther`() {
        startToNewMarkers()
        aim(0.0, -(AlignConfig.RAY_PINCH_MAX_M + 0.5))
        assertEquals(listOf(AlignNotice.AIM_CLOSER), last.notices)
        assertEquals(AlignStep.PinchA(PinchPurpose.NEW_MARKERS), state.step)
        aim(0.0, -AlignConfig.RAY_PINCH_MAX_M)
        assertEquals(AlignStep.PinchB(PinchPurpose.NEW_MARKERS), state.step)
    }

    @Test
    fun `a return visit can aim at both markers from one spot`() {
        plan = markedPlan()
        send(AlignEvent.Start())
        send(AlignEvent.GroundOk)
        aim(0.0, -1.0, 3.0, 4.0)
        aim(6.0, -1.0, 3.0, 4.0)
        assertEquals(AlignStep.Aligned, state.step)
        assertEquals(AlignSource.MARKERS, state.source)
        assertTransform(0.0, 0.0, -1.0)
    }

    @Test
    fun `the debug skip aligns with its markers`() {
        send(AlignEvent.DebugSkip)
        assertEquals(AlignStep.Aligned, state.step)
        assertEquals("Debug A", plan.site.marker(MarkerId.A)!!.label)
        assertEquals(5.0, plan.site.marker(MarkerId.B)!!.x, EPS)
    }

    private companion object {
        const val EPS = 1e-9
        const val NOW = 5000L
    }
}
