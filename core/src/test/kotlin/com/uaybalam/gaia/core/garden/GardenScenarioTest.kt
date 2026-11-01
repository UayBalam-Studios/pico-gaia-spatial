package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.TestFixtures
import com.uaybalam.gaia.core.editor.EditContext
import com.uaybalam.gaia.core.editor.EditorIntent
import com.uaybalam.gaia.core.editor.EditorReducer
import com.uaybalam.gaia.core.editor.EditorState
import com.uaybalam.gaia.core.editor.SnapSettings
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.log.Evt
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.plan.PlanAction
import com.uaybalam.gaia.core.plan.PlanReducer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * §6.8's garden scenarios: scripted head poses, ground hits and anchor results drive `AlignmentFlow`, `EditorReducer` and
 * `PlanReducer` together, as `GardenSession` does. The 70 × 70 m scenario needs Phase 4's corners.
 */
class GardenScenarioTest {
    private val ctx = TestFixtures.context()
    private var plan: Plan = TestFixtures.plan()
    private var align = AlignState()
    private var editor = EditorState()
    private val log = ArrayList<Evt>()
    private val notices = ArrayList<AlignNotice>()

    private fun send(event: AlignEvent) {
        val result = AlignmentFlow.reduce(align, event, plan, NOW)
        align = result.state
        for (action in result.actions) apply(action)
        log += result.events
        notices += result.notices
    }

    private fun apply(action: PlanAction) {
        val result = PlanReducer.reduce(plan, action, ctx)
        plan = result.plan
        log += result.events
    }

    private fun pinch(at: Vec2, user: Vec2) = send(AlignEvent.Pinch(at, user))

    private fun edit(intent: EditorIntent, user: UserPose) {
        val edit = EditContext(plan, TestFixtures.catalog, SnapSettings(true, 0.25), AlignmentFlow.canEdit(align, plan), user)
        val result = EditorReducer.reduce(editor, intent, edit)
        editor = result.state
        log += result.events
        result.action?.let(::apply)
    }

    private fun userOnPlan(stage: Vec2, heading: Double): UserPose {
        val t = align.transform!!
        return UserPose(AlignMath.toPlan(t, stage), AlignMath.toPlanHeading(heading, t.psiDeg))
    }

    /** Visit 1's Stage point in a visit whose Stage frame is turned by ψ 30° and moved by t (1, 2). */
    private fun moved(p: Vec2): Vec2 = AlignMath.rotate(PSI, p) + Vec2(1.0, 2.0)

    private fun visitOne() {
        send(AlignEvent.Start(anchorsAvailable = true))
        send(AlignEvent.GroundOk)
        pinch(Vec2(0.0, -1.0), Vec2(0.0, 0.0))
        pinch(Vec2(6.0, -1.0), Vec2(5.0, -0.5))
        send(AlignEvent.Label(MarkerId.A, "Gate post"))
        send(AlignEvent.Label(MarkerId.B, "Shed corner"))
        val user = userOnPlan(Vec2(0.0, 0.0), FACING_MINUS_Z)
        edit(EditorIntent.Arm("bed"), user)
        edit(EditorIntent.GroundTap(AlignMath.toPlan(align.transform!!, Vec2(2.0, -3.0))), user)
    }

    private fun visitTwo() {
        send(AlignEvent.Start(anchorsAvailable = true))
        send(AlignEvent.AnchorsLoaded(align.loadToken, emptyMap(), "not_found"))
        send(AlignEvent.GroundOk)
        pinch(moved(Vec2(0.0, -1.0)), moved(Vec2(0.0, 0.0)))
        pinch(moved(Vec2(6.0, -1.0)), moved(Vec2(5.0, -0.5)))
    }

    private fun bedOnStage(): Vec2 {
        val bed = plan.items.single()
        return AlignMath.toStage(align.transform!!, Vec2(bed.x, bed.z))
    }

    @Test
    fun `visit 1 rebases onto the markers and places a bed`() {
        visitOne()
        val t = align.transform!!
        assertEquals(0.0, t.psiDeg, EPS)
        assertEquals(0.0, t.tx, EPS)
        assertEquals(-1.0, t.tz, EPS)
        assertEquals(Vec2.ZERO, plan.site.marker(MarkerId.A)!!.let { Vec2(it.x, it.z) })
        assertEquals(Vec2(6.0, 0.0), plan.site.marker(MarkerId.B)!!.let { Vec2(it.x, it.z) })
        assertTrue(AlignNotice.MARKERS_SHORT in notices)

        val bed = plan.items.single()
        assertEquals(2.0, bed.x, EPS)
        assertEquals(-2.0, bed.z, EPS)
        assertEquals(30.0, bed.yawDeg, EPS)
        val placed = log.single { it.name == "item_placed" }
        assertEquals(3.61, placed["dist"] as Double, 0.005)
    }

    @Test
    fun `visit 2 pinches the same real spots after the Stage moved`() {
        visitOne()
        val bedInVisitOne = bedOnStage()
        align = align.copy(step = AlignStep.NotStarted, transform = null, source = null)
        log.clear()

        assertEquals(1.5, moved(Vec2(0.0, -1.0)).x, 1e-3)
        assertEquals(1.134, moved(Vec2(0.0, -1.0)).z, 1e-3)
        assertEquals(6.696, moved(Vec2(6.0, -1.0)).x, 1e-3)
        assertEquals(4.134, moved(Vec2(6.0, -1.0)).z, 1e-3)

        // Visit 1's plan had no anchor ids stored by the flow itself; FR-07 stores them, and this load fails anyway.
        apply(PlanAction.SetMarkerAnchors("id-a", "id-b"))
        visitTwo()

        val done = log.single { it.name == "align_done" }
        assertEquals(AlignSource.MARKERS, done["source"])
        assertEquals(30.0, done["psi"] as Double, 1e-6)
        assertEquals(1.50, done["tx"] as Double, 1e-3)
        assertEquals(1.13, done["tz"] as Double, 0.01)
        assertEquals(0.0, done["residual"] as Double, 1e-6)

        val bed = bedOnStage()
        val expected = moved(bedInVisitOne)
        assertEquals(expected.x, bed.x, 1e-6)
        assertEquals(expected.z, bed.z, 1e-6)
        assertEquals(4.232, bed.x, 1e-3)
        assertEquals(0.402, bed.z, 1e-3)
    }

    @Test
    fun `visit 3 finds both anchors shifted a little`() {
        visitOne()
        align = align.copy(step = AlignStep.NotStarted, transform = null, source = null)
        apply(PlanAction.SetMarkerAnchors("id-a", "id-b"))
        visitTwo()
        val bedInVisitTwo = bedOnStage()
        val a = AlignMath.toStage(align.transform!!, Vec2.ZERO)
        val b = AlignMath.toStage(align.transform!!, Vec2(6.0, 0.0))
        val axis = AnchorNaming.axisOf(AnchorNaming.yawDeg(a, b))
        align = align.copy(step = AlignStep.NotStarted, transform = null, source = null)
        log.clear()

        send(AlignEvent.Start(anchorsAvailable = true))
        val shifted =
            mapOf(
                MarkerId.A to AnchorPose(a.x + SHIFT, 0.0, a.z, axis.x, axis.z),
                MarkerId.B to AnchorPose(b.x + SHIFT, 0.0, b.z, axis.x, axis.z),
            )
        send(AlignEvent.AnchorsLoaded(align.loadToken, shifted))

        assertEquals(AlignSource.ANCHORS, align.source)
        assertEquals(AlignStep.Aligned, align.step)
        assertEquals(0.0, align.residualM, 1e-6)
        assertEquals(SHIFT, bedOnStage().distanceTo(bedInVisitTwo), 1e-6)
        assertTrue(AlignmentFlow.canEdit(align, plan))
    }

    private companion object {
        const val NOW = 5000L
        const val EPS = 1e-9
        const val PSI = 30.0
        const val SHIFT = 0.03
        const val FACING_MINUS_Z = 270.0
    }
}
