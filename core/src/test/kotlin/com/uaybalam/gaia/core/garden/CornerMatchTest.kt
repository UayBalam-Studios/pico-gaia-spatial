package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.TestFixtures
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.log.Evt
import com.uaybalam.gaia.core.plan.PlaceSource
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.plan.PlanAction
import com.uaybalam.gaia.core.plan.PlanReducer
import com.uaybalam.gaia.core.plan.PlotShape
import com.uaybalam.gaia.core.plan.PlotSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** FR-06's CORNERS and FIT purposes and FR-18's side offer. */
class CornerMatchTest {
    private val ctx = TestFixtures.context()
    private var plan: Plan = TestFixtures.plan()
    private var state = AlignState()
    private var last = AlignResult(state)
    private val log = ArrayList<Evt>()

    private fun apply(action: PlanAction) {
        val result = PlanReducer.reduce(plan, action, ctx)
        plan = result.plan
        log += result.events
    }

    private fun send(event: AlignEvent): AlignResult {
        val result = AlignmentFlow.reduce(state, event, plan, NOW)
        state = result.state
        last = result
        log += result.events
        result.actions.forEach(::apply)
        return result
    }

    private fun evt(name: String) = log.last { it.name == name }

    private fun typed(w: Double, d: Double) = apply(PlanAction.SetRect(w, d))

    private fun toFirstPinch() {
        send(AlignEvent.Start())
        send(AlignEvent.GroundOk)
    }

    private fun pinchBoth(a: Vec2, b: Vec2) {
        send(AlignEvent.Here(a))
        send(AlignEvent.Here(b))
    }

    private fun assertPoint(x: Double, z: Double, p: Vec2) {
        assertEquals(x, p.x, EPS)
        assertEquals(z, p.z, EPS)
    }

    @Test
    fun `a typed plot starts from its corners with the longest edge`() {
        typed(15.0, 10.0)
        send(AlignEvent.Start())
        assertEquals("corners", evt("align_started")["from"])
        assertEquals(AlignStep.GroundCheck, state.step)
        send(AlignEvent.GroundOk)
        assertEquals(AlignStep.PinchA(PinchPurpose.CORNERS), state.step)
        assertEquals(0, state.cornerI)
        assertEquals(1, state.cornerJ)
        assertNull("The plan shows only once it's placed", state.transform)
    }

    @Test
    fun `a short pair gets the side offer with the FR-18 numbers`() {
        typed(15.0, 10.0)
        toFirstPinch()
        pinchBoth(Vec2(0.0, 0.0), Vec2(14.62, 0.0))
        assertEquals(AlignStep.SideOffer, state.step)
        assertEquals(0, state.sideEdge)
        val matched = evt("corners_matched")
        assertEquals(0, matched["i"])
        assertEquals(1, matched["j"])
        assertEquals(-0.38, matched["residual"] as Double, EPS)
        assertEquals(0.0, state.pendingFit!!.transform.psiDeg, EPS)
        assertEquals(7.31, state.pendingFit!!.transform.tx, EPS)
        assertEquals(5.0, state.pendingFit!!.transform.tz, EPS)
    }

    @Test
    fun `Update side changes the rectangle, fits again and sets the markers there`() {
        typed(15.0, 10.0)
        toFirstPinch()
        pinchBoth(Vec2(0.0, 0.0), Vec2(14.62, 0.0))
        send(AlignEvent.SideUpdate)

        val side = evt("side_updated")
        assertEquals(0, side["edge"])
        assertEquals(15.0, side["from"] as Double, EPS)
        assertEquals(14.62, side["to"] as Double, EPS)
        assertEquals(PlotShape.RECT, plan.plot.shape)
        assertEquals(PlotSource.EDITED, plan.plot.source)
        assertPoint(-7.31, -5.0, plan.plot.vertices[0])
        assertPoint(7.31, -5.0, plan.plot.vertices[1])
        assertPoint(7.31, 5.0, plan.plot.vertices[2])
        assertPoint(-7.31, 5.0, plan.plot.vertices[3])
        assertEquals(146.20, evt("plot_changed")["area"] as Double, EPS)
        assertEquals(49.24, evt("plot_changed")["perimeter"] as Double, EPS)
        val done = evt("align_done")
        assertEquals(AlignSource.CORNERS, done["source"])
        assertEquals(7.31, done["tx"] as Double, EPS)
        assertEquals(5.0, done["tz"] as Double, EPS)
        assertEquals(0.0, done["residual"] as Double, EPS)
        assertEquals(14.62, evt("markers_set")["dist"] as Double, EPS)
        val markerA = plan.site.marker(MarkerId.A)!!
        val markerB = plan.site.marker(MarkerId.B)!!
        assertEquals("Corner A", markerA.label)
        assertEquals("Corner B", markerB.label)
        assertEquals(-7.31, markerA.x, EPS)
        assertEquals(7.31, markerB.x, EPS)
        assertEquals(AnchorRequest.ReplaceBoth(emptyMap()), last.anchors)
        assertEquals(AlignStep.Aligned, state.step)
        assertTrue(AlignmentFlow.canEdit(state, plan))
    }

    @Test
    fun `Keep changes nothing but the alignment`() {
        typed(15.0, 10.0)
        toFirstPinch()
        pinchBoth(Vec2(0.0, 0.0), Vec2(14.62, 0.0))
        val before = plan.plot
        send(AlignEvent.SideKeep)
        assertEquals(before, plan.plot)
        assertEquals(-0.38, state.residualM, EPS)
        assertEquals(AlignSource.CORNERS, state.source)
        assertEquals(15.0, plan.site.marker(MarkerId.B)!!.x * 2, EPS)
    }

    @Test
    fun `a pair within 5 cm of the plan needs no offer`() {
        typed(15.0, 10.0)
        toFirstPinch()
        pinchBoth(Vec2(0.0, 0.0), Vec2(14.97, 0.0))
        assertEquals(AlignStep.Aligned, state.step)
        assertEquals(AlignSource.CORNERS, state.source)
        assertTrue(plan.site.hasMarkers)
        assertTrue(log.any { it.name == "corners_matched" })
    }

    @Test
    fun `corners are lettered in their markers' labels from the app`() {
        typed(15.0, 10.0)
        send(AlignEvent.Start())
        send(AlignEvent.GroundOk)
        send(AlignEvent.PickCorners(1, 2))
        for (at in listOf(Vec2(0.0, 0.0), Vec2(0.0, 10.0))) {
            val result = AlignmentFlow.reduce(state, AlignEvent.Here(at), plan, NOW) { "Esquina $it" }
            state = result.state
            result.actions.forEach(::apply)
        }
        assertEquals("Esquina B", plan.site.marker(MarkerId.A)!!.label)
        assertEquals("Esquina C", plan.site.marker(MarkerId.B)!!.label)
    }

    @Test
    fun `non-adjacent corners a little off the plan are used with a notice`() {
        typed(30.0, 40.0)
        toFirstPinch()
        send(AlignEvent.PickCorners(0, 2))
        pinchBoth(Vec2(0.0, 0.0), Vec2(50.30, 0.0))
        assertEquals(AlignStep.Aligned, state.step)
        assertEquals(AlignSource.CORNERS, state.source)
        assertEquals(0.30, state.residualM, EPS)
        assertEquals(0.30, evt("align_residual_high")["residual"] as Double, EPS)
        assertEquals(listOf(AlignNotice.CORNERS_OFF), last.notices)
    }

    @Test
    fun `non-adjacent corners far off the plan start the taps again`() {
        typed(30.0, 40.0)
        toFirstPinch()
        send(AlignEvent.PickCorners(0, 2))
        pinchBoth(Vec2(0.0, 0.0), Vec2(51.5, 0.0))
        assertEquals(AlignStep.PinchA(PinchPurpose.CORNERS), state.step)
        assertEquals("retry", evt("align_residual_high")["action"])
        assertEquals(listOf(AlignNotice.CORNERS_RETRY), last.notices)
        assertEquals(0, state.cornerI)
        assertEquals(2, state.cornerJ)
    }

    @Test
    fun `non-adjacent corners close to the plan just align`() {
        typed(30.0, 40.0)
        toFirstPinch()
        send(AlignEvent.PickCorners(0, 2))
        pinchBoth(Vec2(0.0, 0.0), Vec2(50.20, 0.0))
        assertEquals(AlignStep.Aligned, state.step)
    }

    @Test
    fun `a polygon's side updates by itself and moves its end corner`() {
        apply(PlanAction.SetBoundary(listOf(Vec2(0.0, 0.0), Vec2(10.0, 0.0), Vec2(10.0, 8.0), Vec2(0.0, 8.0))))
        toFirstPinch()
        pinchBoth(Vec2(0.0, 0.0), Vec2(9.5, 0.0))
        send(AlignEvent.SideUpdate)
        assertEquals(PlotShape.POLYGON, plan.plot.shape)
        assertEquals(PlotSource.EDITED, plan.plot.source)
        assertPoint(9.5, 0.0, plan.plot.vertices[1])
        assertPoint(10.0, 8.0, plan.plot.vertices[2])
        assertEquals(0.0, state.residualM, EPS)
    }

    @Test
    fun `an update that would cross the boundary leaves the offer up with the reason`() {
        val bent = listOf(Vec2(0.0, 0.0), Vec2(10.0, 0.0), Vec2(5.0, 1.0), Vec2(5.0, 8.0), Vec2(0.0, 8.0))
        apply(PlanAction.SetBoundary(bent))
        toFirstPinch()
        // Stretching side B → C to 30 m pushes corner C far past the other sides.
        send(AlignEvent.PickCorners(1, 2))
        pinchBoth(Vec2(0.0, 0.0), Vec2(30.0, 0.0))
        assertEquals(AlignStep.SideOffer, state.step)
        val before = plan.plot
        send(AlignEvent.SideUpdate)
        assertEquals(AlignStep.SideOffer, state.step)
        assertEquals(listOf(AlignNotice.BOUNDARY_CROSS), last.notices)
        assertEquals(before, plan.plot)
    }

    @Test
    fun `a rectangle a Fit has turned updates by its side, not by turning back`() {
        typed(15.0, 10.0)
        apply(PlanAction.TransformBoundary(30.0, 0.0, 0.0))
        toFirstPinch()
        pinchBoth(Vec2(0.0, 0.0), Vec2(14.62, 0.0))
        val v0 = plan.plot.vertices[0]
        send(AlignEvent.SideUpdate)
        assertEquals(PlotShape.POLYGON, plan.plot.shape)
        assertEquals(v0, plan.plot.vertices[0])
        assertEquals(14.62, plan.plot.vertices[0].distanceTo(plan.plot.vertices[1]), EPS)
    }

    @Test
    fun `corners under 3 m apart can't be markers, so two landmarks come next`() {
        typed(2.0, 2.0)
        toFirstPinch()
        pinchBoth(Vec2(0.0, 0.0), Vec2(2.0, 0.0))
        assertEquals(AlignSource.CORNERS, state.source)
        assertEquals(AlignStep.PinchA(PinchPurpose.NEW_MARKERS), state.step)
        assertFalse(plan.site.hasMarkers)
        assertNull(last.anchors)
    }

    @Test
    fun `the corner list refuses a pair closer than 3 m and the same corner twice`() {
        typed(15.0, 2.0)
        toFirstPinch()
        send(AlignEvent.PickCorners(0, 3))
        assertEquals(0, state.cornerI)
        assertEquals(1, state.cornerJ)
        send(AlignEvent.PickCorners(0, 0))
        assertEquals(1, state.cornerJ)
        send(AlignEvent.PickCorners(2, 0))
        assertEquals(2, state.cornerI)
        assertEquals(0, state.cornerJ)
    }

    @Test
    fun `changing the first corner after its pinch asks for it again, and the second doesn't`() {
        typed(15.0, 10.0)
        toFirstPinch()
        send(AlignEvent.Here(Vec2(0.0, 0.0)))
        send(AlignEvent.PickCorners(0, 2))
        assertEquals(AlignStep.PinchB(PinchPurpose.CORNERS), state.step)
        assertPoint(0.0, 0.0, state.a!!)
        send(AlignEvent.PickCorners(3, 2))
        assertEquals(AlignStep.PinchA(PinchPurpose.CORNERS), state.step)
        assertNull(state.a)
    }

    private fun markedAndAligned() {
        typed(15.0, 10.0)
        toFirstPinch()
        pinchBoth(Vec2(0.0, 0.0), Vec2(15.0, 0.0))
        assertEquals(AlignStep.Aligned, state.step)
    }

    @Test
    fun `Re-align by two corners keeps the markers' plan positions and asks for new anchors`() {
        markedAndAligned()
        apply(PlanAction.SetMarkerAnchors("id-a", "id-b"))
        val markers = plan.site.markers
        send(AlignEvent.RealignCorners)
        assertEquals(AlignStep.PinchA(PinchPurpose.CORNERS), state.step)
        assertTrue(state.fromAligned)
        pinchBoth(Vec2(1.0, 1.0), Vec2(1.0, 16.0))
        assertEquals(AlignStep.Aligned, state.step)
        assertEquals(markers, plan.site.markers)
        assertEquals(AnchorRequest.ReplaceBoth(mapOf(MarkerId.A to "id-a", MarkerId.B to "id-b")), last.anchors)
        assertEquals(90.0, state.transform!!.psiDeg, EPS)
    }

    @Test
    fun `an updated side moves the markers set from those corners and no others`() {
        markedAndAligned()
        val a = plan.site.marker(MarkerId.A)!!
        send(AlignEvent.RealignCorners)
        send(AlignEvent.PickCorners(1, 2))
        pinchBoth(Vec2(15.0, 0.0), Vec2(15.0, 9.0))
        assertEquals(AlignStep.SideOffer, state.step)
        send(AlignEvent.SideUpdate)
        // Corner B moved with the rectangle's new depth, so marker B followed; marker A was on corner A, which also moved.
        assertEquals(9.0, plan.plot.vertices[2].z - plan.plot.vertices[1].z, EPS)
        assertEquals(a.label, plan.site.marker(MarkerId.A)!!.label)
        assertPoint(7.5, -4.5, Vec2(plan.site.marker(MarkerId.B)!!.x, plan.site.marker(MarkerId.B)!!.z))
    }

    @Test
    fun `Cancel returns to the alignment unchanged`() {
        markedAndAligned()
        val transform = state.transform
        send(AlignEvent.FitBoundary)
        assertEquals(AlignStep.PinchA(PinchPurpose.FIT), state.step)
        send(AlignEvent.Cancel)
        assertEquals(AlignStep.Aligned, state.step)
        assertEquals(transform, state.transform)
    }

    @Test
    fun `a Rebase discards the pinches and asks again, side offer included`() {
        typed(15.0, 10.0)
        toFirstPinch()
        pinchBoth(Vec2(0.0, 0.0), Vec2(14.0, 0.0))
        assertEquals(AlignStep.SideOffer, state.step)
        send(AlignEvent.Rebase("recenter"))
        assertEquals(AlignStep.PinchA(PinchPurpose.CORNERS), state.step)
        assertNull(state.a)
        assertNull(state.pendingFit)
        assertNull(state.sideEdge)
    }

    @Test
    fun `a Rebase during Fit keeps its purpose`() {
        markedAndAligned()
        send(AlignEvent.FitBoundary)
        send(AlignEvent.Here(Vec2.ZERO))
        send(AlignEvent.Rebase("resume"))
        assertEquals(AlignStep.PinchA(PinchPurpose.FIT), state.step)
        assertTrue(state.fromAligned)
    }

    @Test
    fun `there's nothing to re-align to or fit without a boundary`() {
        apply(PlanAction.SetMarkers(Vec2.ZERO, "Gate", Vec2(6.0, 0.0), "Tree"))
        send(AlignEvent.DebugIdentity)
        send(AlignEvent.RealignCorners)
        assertEquals(AlignStep.Aligned, state.step)
        send(AlignEvent.FitBoundary)
        assertEquals(AlignStep.Aligned, state.step)
    }

    @Test
    fun `Fit moves only the boundary onto the pinches`() {
        typed(10.0, 10.0)
        apply(PlanAction.SetMarkers(Vec2.ZERO, "Gate", Vec2(6.0, 0.0), "Tree"))
        apply(PlanAction.PlaceItem("bed", 1.0, 1.0, 0.0, PlaceSource.DEBUG))
        send(AlignEvent.DebugIdentity)
        val markers = plan.site.markers
        val items = plan.items
        val transform = state.transform
        send(AlignEvent.FitBoundary)
        send(AlignEvent.PickCorners(0, 1))
        pinchBoth(Vec2(2.0, 3.0), Vec2(12.0, 3.0))

        val fitted = evt("boundary_fitted")
        assertEquals(0.0, fitted["psi"] as Double, EPS)
        assertEquals(0.0, fitted["residual"] as Double, EPS)
        assertPoint(2.0, 3.0, plan.plot.vertices[0])
        assertPoint(12.0, 3.0, plan.plot.vertices[1])
        assertEquals(AlignStep.Aligned, state.step)
        assertFalse(state.fromAligned)
        assertEquals(transform, state.transform)
        assertEquals(markers, plan.site.markers)
        assertEquals(items, plan.items)
        assertNull(last.anchors)
    }

    private companion object {
        const val NOW = 5000L
        const val EPS = 1e-6
    }
}
