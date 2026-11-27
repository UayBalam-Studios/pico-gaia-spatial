package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.TestFixtures
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.plan.PlacedItem
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.plan.PlanAction
import com.uaybalam.gaia.core.plan.PlanReducer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** FR-06's anchors, Re-align, Change markers and Rebase. `AlignmentFlowStartTest` has the first visit and the pinches. */
class AlignmentFlowTest {
    private val ctx = TestFixtures.context()
    private var plan: Plan = marked("id-a", "id-b")
    private var state = AlignState()
    private var last = AlignResult(state)
    private var now = NOW

    private fun marked(idA: String?, idB: String?): Plan {
        val set = PlanReducer.reduce(TestFixtures.plan(), PlanAction.SetMarkers(Vec2.ZERO, "Gate", Vec2(6.0, 0.0), "Tree"), ctx).plan
        return PlanReducer.reduce(set, PlanAction.SetMarkerAnchors(idA, idB), ctx).plan
    }

    private fun send(event: AlignEvent): AlignResult {
        val result = AlignmentFlow.reduce(state, event, plan, now)
        state = result.state
        for (action in result.actions) plan = PlanReducer.reduce(plan, action, ctx).plan
        last = result
        return result
    }

    private fun pinch(x: Double, z: Double) = send(AlignEvent.Pinch(Vec2(x, z), Vec2(x, z)))

    private fun names() = last.events.map { it.name }

    private fun load(vararg poses: Pair<MarkerId, AnchorPose>, reason: String? = null) =
        send(AlignEvent.AnchorsLoaded(state.loadToken, poses.toMap(), reason))

    /** The markers A (0, 0) and B (6, 0) at Stage (0, −1) and (6, −1): ψ 0, t (0, −1). */
    private fun poseA(y: Double = 0.0) = AnchorPose(0.0, y, -1.0, 1.0, 0.0)

    private fun poseB(y: Double = 0.0) = AnchorPose(6.0, y, -1.0, 1.0, 0.0)

    private fun startLoading() {
        send(AlignEvent.Start(anchorsAvailable = true))
        assertEquals(AlignStep.LoadingAnchors, state.step)
    }

    private fun alignByAnchors() {
        startLoading()
        load(MarkerId.A to poseA(), MarkerId.B to poseB())
        assertEquals(AlignSource.ANCHORS, state.source)
    }

    private fun alignByPinches() {
        plan = marked(null, null)
        send(AlignEvent.Start(anchorsAvailable = true))
        send(AlignEvent.GroundOk)
        pinch(0.0, -1.0)
        pinch(6.0, -1.0)
        assertEquals(AlignSource.MARKERS, state.source)
    }

    private fun assertTransform(psi: Double, tx: Double, tz: Double) {
        val t = state.transform!!
        assertEquals(psi, t.psiDeg, EPS)
        assertEquals(tx, t.tx, EPS)
        assertEquals(tz, t.tz, EPS)
    }

    @Test
    fun `a visit with anchors starts by loading them`() {
        send(AlignEvent.Start(anchorsAvailable = true))
        assertEquals(listOf("align_started", "align_step", "anchors_load_started"), names())
        assertEquals("anchors", last.events[0]["from"])
        assertEquals(2, last.events[2]["count"])
        assertEquals(AnchorRequest.Load(state.loadToken, mapOf(MarkerId.A to "id-a", MarkerId.B to "id-b")), last.anchors)
    }

    @Test
    fun `both anchors align, with the ground at their mean height`() {
        startLoading()
        now = NOW + 40
        load(MarkerId.A to poseA(0.10), MarkerId.B to poseB(0.20))
        assertEquals(AlignStep.Aligned, state.step)
        assertEquals(AlignSource.ANCHORS, state.source)
        assertTransform(0.0, 0.0, -1.0)
        assertEquals(0.15, state.groundY, EPS)
        assertEquals(0.15, state.transform!!.groundY, EPS)
        assertEquals(0.0, state.residualM, EPS)
        assertEquals(40L, last.events.first { it.name == "anchors_loaded" }["ms"])
        assertEquals(2, last.events.first { it.name == "anchors_loaded" }["count"])
        assertEquals("anchors", last.events.first { it.name == "ground_set" }["source"])
        assertEquals(now, plan.site.lastAlignedAtMs)
        assertNull(last.anchors)
        assertTrue(AlignmentFlow.canEdit(state, plan))
    }

    @Test
    fun `only A by the deadline aligns through it and asks for B`() {
        startLoading()
        load(MarkerId.A to poseA(0.10))
        assertEquals(AlignSource.ANCHOR_ONE, state.source)
        assertTransform(0.0, 0.0, -1.0)
        assertEquals(0.10, state.groundY, EPS)
        assertEquals(AnchorRequest.CreateMissing(MarkerId.B), last.anchors)
        assertEquals(1, last.events.first { it.name == "anchors_loaded" }["count"])
    }

    @Test
    fun `only B gives the same transform and asks for A`() {
        startLoading()
        load(MarkerId.A to poseA())
        val viaA = state.transform!!
        state = AlignState()
        startLoading()
        load(MarkerId.B to poseB())
        assertEquals(AlignSource.ANCHOR_ONE, state.source)
        assertEquals(viaA.psiDeg, state.transform!!.psiDeg, EPS)
        assertEquals(viaA.tx, state.transform!!.tx, EPS)
        assertEquals(viaA.tz, state.transform!!.tz, EPS)
        assertEquals(AnchorRequest.CreateMissing(MarkerId.A), last.anchors)
    }

    @Test
    fun `one anchor keeps its direction when the plan is turned`() {
        // Stage A (1.5, 1.134), and its local +X along ψ 30°.
        val axis = AnchorNaming.axisOf(AnchorNaming.yawDeg(Vec2(1.5, 1.134), Vec2(6.696, 4.134)))
        startLoading()
        load(MarkerId.A to AnchorPose(1.5, 0.0, 1.134, axis.x, axis.z))
        assertEquals(30.0, state.transform!!.psiDeg, 1e-3)
        assertEquals(1.5, state.transform!!.tx, 1e-3)
        assertEquals(1.134, state.transform!!.tz, 1e-3)
    }

    @Test
    fun `a plan with one stored id loads that one`() {
        plan = marked(null, "id-b")
        send(AlignEvent.Start(anchorsAvailable = true))
        assertEquals(AnchorRequest.Load(state.loadToken, mapOf(MarkerId.B to "id-b")), last.anchors)
        assertEquals(1, last.events.last()["count"])
        load(MarkerId.B to poseB())
        assertEquals(AlignSource.ANCHOR_ONE, state.source)
        assertEquals(AnchorRequest.CreateMissing(MarkerId.A), last.anchors)
    }

    @Test
    fun `no anchors found goes to the ground check and then the markers`() {
        startLoading()
        load()
        assertEquals(AlignStep.GroundCheck, state.step)
        assertEquals("none", last.events.first { it.name == "anchors_load_failed" }["reason"])
        assertFalse(last.events.first { it.name == "anchor_loaded" }["ok"] as Boolean)
        send(AlignEvent.GroundOk)
        assertEquals(AlignStep.PinchA(PinchPurpose.MARKERS), state.step)
    }

    @Test
    fun `an error goes the same way with its reason`() {
        startLoading()
        load(reason = "not_found")
        assertEquals(AlignStep.GroundCheck, state.step)
        assertEquals("not_found", last.events.first { it.name == "anchors_load_failed" }["reason"])
    }

    @Test
    fun `an anchor after the deadline is ignored`() {
        startLoading()
        val token = state.loadToken
        load()
        assertEquals(AlignStep.GroundCheck, state.step)
        send(AlignEvent.AnchorsLoaded(token, mapOf(MarkerId.A to poseA(), MarkerId.B to poseB())))
        assertEquals(AlignStep.GroundCheck, state.step)
        assertNull(state.transform)
        assertTrue(last.events.isEmpty())
    }

    @Test
    fun `pinching instead drops the load`() {
        startLoading()
        val token = state.loadToken
        send(AlignEvent.PinchInstead)
        assertEquals(AlignStep.GroundCheck, state.step)
        send(AlignEvent.AnchorsLoaded(token, mapOf(MarkerId.A to poseA(), MarkerId.B to poseB())))
        assertEquals(AlignStep.GroundCheck, state.step)
    }

    @Test
    fun `without anchors or their store a visit pinches the markers`() {
        plan = marked(null, null)
        send(AlignEvent.Start(anchorsAvailable = true))
        assertEquals(AlignStep.GroundCheck, state.step)
        assertEquals("markers", last.events[0]["from"])
        plan = marked("id-a", "id-b")
        send(AlignEvent.Start(anchorsAvailable = false))
        assertEquals(AlignStep.GroundCheck, state.step)
        assertNull(last.anchors)
    }

    @Test
    fun `a residual of 0_50 is used with a notice, with no question`() {
        alignByPinches()
        send(AlignEvent.RealignMarkers)
        pinch(0.0, -1.0)
        pinch(6.5, -1.0)
        assertEquals(AlignStep.Aligned, state.step)
        assertEquals(AlignSource.MARKERS, state.source)
        assertEquals(0.50, state.residualM, EPS)
        val high = last.events.first { it.name == "align_residual_high" }
        assertEquals(0.50, high["residual"] as Double, EPS)
        assertEquals("used", high["action"])
        assertEquals(listOf(AlignNotice.MARKERS_OFF), last.notices)
        assertTrue(last.anchors is AnchorRequest.ReplaceBoth)
    }

    @Test
    fun `a residual over 1 m starts the re-align's taps again, and Cancel still returns`() {
        alignByPinches()
        val before = state.transform
        send(AlignEvent.RealignMarkers)
        pinch(0.0, -1.0)
        pinch(7.5, -1.0)
        assertEquals(AlignStep.PinchA(PinchPurpose.MARKERS), state.step)
        assertNull(state.a)
        assertEquals("retry", last.events.first { it.name == "align_residual_high" }["action"])
        assertEquals(listOf(AlignNotice.MARKERS_RETRY), last.notices)
        assertNull(last.anchors)
        assertEquals(before, state.transform)
        send(AlignEvent.Cancel)
        assertEquals(AlignStep.Aligned, state.step)
        assertEquals(before, state.transform)
    }

    @Test
    fun `aligning by pinches replaces the old anchors`() {
        startLoading()
        load()
        send(AlignEvent.GroundOk)
        pinch(0.0, -1.0)
        pinch(6.0, -1.0)
        assertEquals(AlignSource.MARKERS, state.source)
        assertEquals(AnchorRequest.ReplaceBoth(mapOf(MarkerId.A to "id-a", MarkerId.B to "id-b")), last.anchors)
    }

    @Test
    fun `Rebase from anchors reloads them, keeping the plan shown`() {
        alignByAnchors()
        val before = state.transform
        val token = state.loadToken
        send(AlignEvent.Rebase("recenter", anchorsAvailable = true))
        assertEquals(AlignStep.LoadingAnchors, state.step)
        assertEquals(before, state.transform)
        assertEquals(token + 1, state.loadToken)
        assertTrue(last.anchors is AnchorRequest.Load)
        assertFalse(AlignmentFlow.canEdit(state, plan))
        load(MarkerId.A to AnchorPose(1.0, 0.0, -1.0, 1.0, 0.0), MarkerId.B to AnchorPose(7.0, 0.0, -1.0, 1.0, 0.0))
        assertEquals(AlignSource.ANCHORS, state.source)
        assertTransform(0.0, 1.0, -1.0)
        assertFalse(state.stale)
        assertNull(state.rebaseReason)
    }

    @Test
    fun `a reload that finds nothing stays aligned and stale`() {
        alignByAnchors()
        val before = state.transform
        send(AlignEvent.Rebase("resume", anchorsAvailable = true))
        load()
        assertEquals(AlignStep.Aligned, state.step)
        assertEquals(before, state.transform)
        assertEquals(AlignSource.ANCHORS, state.source)
        assertTrue(state.stale)
        assertEquals("resume", last.events.first { it.name == "align_stale" }["reason"])
        assertTrue(AlignmentFlow.canEdit(state, plan))
    }

    @Test
    fun `a reload that finds one becomes one anchor`() {
        alignByAnchors()
        send(AlignEvent.Rebase("recenter", anchorsAvailable = true))
        load(MarkerId.B to poseB())
        assertEquals(AlignSource.ANCHOR_ONE, state.source)
        assertFalse(state.stale)
        assertEquals(AnchorRequest.CreateMissing(MarkerId.A), last.anchors)
    }

    @Test
    fun `Rebase from anchors with the store gone is stale`() {
        alignByAnchors()
        send(AlignEvent.Rebase("recenter", anchorsAvailable = false))
        assertEquals(AlignStep.Aligned, state.step)
        assertTrue(state.stale)
    }

    @Test
    fun `Rebase from markers is stale`() {
        alignByPinches()
        send(AlignEvent.Rebase("recenter", anchorsAvailable = true))
        assertEquals(AlignStep.Aligned, state.step)
        assertTrue(state.stale)
        assertEquals("recenter", last.events.single()["reason"])
        assertNull(last.anchors)
    }

    @Test
    fun `a fresh alignment clears stale`() {
        alignByPinches()
        send(AlignEvent.Rebase("recenter"))
        assertTrue(state.stale)
        send(AlignEvent.RealignMarkers)
        pinch(0.0, -1.0)
        pinch(6.0, -1.0)
        assertFalse(state.stale)
    }

    @Test
    fun `Rebase while loading restarts with a new deadline`() {
        startLoading()
        val token = state.loadToken
        now = NOW + 3000
        send(AlignEvent.Rebase("recenter", anchorsAvailable = true))
        assertEquals(AlignStep.LoadingAnchors, state.step)
        assertEquals(token + 1, state.loadToken)
        assertEquals(now, state.loadStartedAtMs)
        assertEquals(AnchorRequest.Load(token + 1, mapOf(MarkerId.A to "id-a", MarkerId.B to "id-b")), last.anchors)
        // The first load's answer belongs to the old frame.
        send(AlignEvent.AnchorsLoaded(token, mapOf(MarkerId.A to poseA(), MarkerId.B to poseB())))
        assertEquals(AlignStep.LoadingAnchors, state.step)
    }

    @Test
    fun `Rebase in a pinch step goes back to A and drops the stored point`() {
        plan = marked(null, null)
        send(AlignEvent.Start())
        send(AlignEvent.GroundOk)
        pinch(0.0, -1.0)
        assertEquals(AlignStep.PinchB(PinchPurpose.MARKERS), state.step)
        send(AlignEvent.Rebase("recenter"))
        assertEquals(AlignStep.PinchA(PinchPurpose.MARKERS), state.step)
        assertNull(state.a)
    }

    @Test
    fun `Rebase during the labels goes back to A`() {
        alignByPinches()
        send(AlignEvent.ChangeMarkers)
        pinch(0.0, -1.0)
        pinch(6.0, -1.0)
        send(AlignEvent.Label(MarkerId.A, "Gate"))
        send(AlignEvent.Rebase("recenter"))
        assertEquals(AlignStep.PinchA(PinchPurpose.NEW_MARKERS), state.step)
        assertNull(state.labelA)
    }

    @Test
    fun `Rebase in the ground check changes nothing`() {
        plan = marked(null, null)
        send(AlignEvent.Start())
        val before = state
        send(AlignEvent.Rebase("recenter"))
        assertEquals(before, state)
        assertTrue(last.events.isEmpty())
    }

    @Test
    fun `Change markers takes new points through toPlan and doesn't rebase`() {
        plan = marked("id-a", "id-b")
        send(AlignEvent.Start())
        send(AlignEvent.GroundOk)
        pinch(0.0, -1.0)
        pinch(6.0, -1.0)
        val before = state.transform
        send(AlignEvent.ChangeMarkers)
        assertEquals(AlignStep.PinchA(PinchPurpose.NEW_MARKERS), state.step)
        assertTrue(state.fromAligned)
        pinch(1.0, -2.0)
        pinch(1.0, 4.0)
        send(AlignEvent.Label(MarkerId.A, "Shed"))
        send(AlignEvent.Label(MarkerId.B, "Oak"))
        assertEquals(AlignStep.Aligned, state.step)
        assertEquals(before, state.transform)
        assertFalse(state.fromAligned)
        val a = plan.site.marker(MarkerId.A)!!
        val b = plan.site.marker(MarkerId.B)!!
        assertEquals("Shed", a.label)
        assertEquals(1.0, a.x, EPS)
        assertEquals(-1.0, a.z, EPS)
        assertEquals(1.0, b.x, EPS)
        assertEquals(5.0, b.z, EPS)
        assertEquals(AnchorRequest.ReplaceBoth(mapOf(MarkerId.A to "id-a", MarkerId.B to "id-b")), last.anchors)
    }

    @Test
    fun `an empty plan changing markers still doesn't rebase`() {
        alignByPinches()
        assertTrue(plan.isEmpty)
        send(AlignEvent.ChangeMarkers)
        pinch(3.0, -1.0)
        pinch(3.0, 5.0)
        send(AlignEvent.Label(MarkerId.A, "Shed"))
        send(AlignEvent.Label(MarkerId.B, "Oak"))
        assertTransform(0.0, 0.0, -1.0)
        assertEquals(3.0, plan.site.marker(MarkerId.A)!!.x, EPS)
    }

    @Test
    fun `Cancel in a step started from ALIGNED changes nothing`() {
        alignByPinches()
        val before = state
        send(AlignEvent.RealignMarkers)
        assertTrue(state.fromAligned)
        pinch(1.0, -1.0)
        send(AlignEvent.Cancel)
        assertEquals(before, state)
        send(AlignEvent.ChangeMarkers)
        send(AlignEvent.Back)
        assertEquals(before, state)
    }

    @Test
    fun `Cancel does nothing in a first visit's steps`() {
        plan = marked(null, null)
        send(AlignEvent.Start())
        send(AlignEvent.GroundOk)
        send(AlignEvent.Cancel)
        assertEquals(AlignStep.PinchA(PinchPurpose.MARKERS), state.step)
    }

    @Test
    fun `Re-align waits for an alignment`() {
        plan = marked(null, null)
        send(AlignEvent.Start())
        send(AlignEvent.RealignMarkers)
        assertEquals(AlignStep.GroundCheck, state.step)
    }

    @Test
    fun `items keep their plan coordinates through a re-alignment`() {
        plan = marked(null, null).copy(items = listOf(PlacedItem("i_1", "bed", 2.0, -2.0, 30.0)))
        send(AlignEvent.Start())
        send(AlignEvent.GroundOk)
        pinch(0.0, -1.0)
        pinch(6.0, -1.0)
        send(AlignEvent.RealignMarkers)
        pinch(1.5, 1.134)
        pinch(6.696, 4.134)
        assertEquals(30.0, state.transform!!.psiDeg, 1e-3)
        assertEquals(PlacedItem("i_1", "bed", 2.0, -2.0, 30.0), plan.items.single())
    }

    @Test
    fun `a refresh re-solves only past its epsilons`() {
        alignByAnchors()
        val before = state.transform
        send(AlignEvent.Refresh(mapOf(MarkerId.A to poseA().copy(x = 0.01), MarkerId.B to poseB().copy(x = 6.01))))
        assertEquals(before, state.transform)
        assertTrue(last.events.isEmpty())

        send(AlignEvent.Refresh(mapOf(MarkerId.A to poseA().copy(x = 0.03), MarkerId.B to poseB().copy(x = 6.03))))
        assertEquals(0.03, state.transform!!.tx, EPS)
        assertEquals(0.03, last.events.single { it.name == "align_refreshed" }["dpos"] as Double, EPS)
        assertEquals(AlignStep.Aligned, state.step)
    }

    @Test
    fun `a refresh notices a turn`() {
        alignByAnchors()
        val turned = AnchorNaming.axisOf(-1.0)
        send(AlignEvent.Refresh(mapOf(MarkerId.A to poseA().copy(axisX = turned.x, axisZ = turned.z), MarkerId.B to poseB())))
        assertEquals("align_refreshed", last.events.single().name)
    }

    @Test
    fun `a refresh applies only to two anchors`() {
        alignByPinches()
        send(AlignEvent.Refresh(mapOf(MarkerId.A to poseA(), MarkerId.B to poseB().copy(x = 9.0))))
        assertTrue(last.events.isEmpty())
    }

    @Test
    fun `align_identity keeps the plan's markers`() {
        plan = marked(null, null)
        send(AlignEvent.Start())
        send(AlignEvent.DebugIdentity)
        assertEquals(AlignStep.Aligned, state.step)
        assertEquals(AlignSource.MARKERS, state.source)
        assertTransform(0.0, 0.0, 0.0)
        assertEquals(6.0, plan.site.marker(MarkerId.B)!!.x, EPS)
    }

    private companion object {
        const val EPS = 1e-9
        const val NOW = 5000L
    }
}
