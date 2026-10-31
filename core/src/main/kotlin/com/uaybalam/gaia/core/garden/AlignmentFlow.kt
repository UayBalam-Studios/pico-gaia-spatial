package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.config.AlignConfig
import com.uaybalam.gaia.core.geom.Angles
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.log.Evt
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.plan.PlanAction
import kotlin.math.abs
import kotlin.math.atan2

/** What the user did during alignment (FR-06, UI-18). Points are Stage meters. */
sealed interface AlignEvent {
    data object Start : AlignEvent

    data object GroundUp : AlignEvent

    data object GroundDown : AlignEvent

    data object GroundOk : AlignEvent

    /** The Site panel's Ground check. */
    data object GroundCheckAgain : AlignEvent

    /** A ground pinch. [user] is the user's ground point, or null without a head pose (no distance gate, FR-30). */
    data class Pinch(val at: Vec2, val user: Vec2?) : AlignEvent

    /** "Here, at my feet". */
    data class Here(val user: Vec2) : AlignEvent

    data object Back : AlignEvent

    data class Label(val marker: MarkerId, val label: String) : AlignEvent

    data object ResidualTry : AlignEvent

    data object ResidualUse : AlignEvent

    /** DBG `align_skip`: ALIGNED(START) at identity, with markers at (0, 0) and (5, 0). */
    data object DebugSkip : AlignEvent
}

/** A notice the flow asks for (UI-22). */
enum class AlignNotice { WALK_CLOSER, MARKERS_CLOSE, MARKERS_FAR, MARKERS_SHORT }

/** The flow's answer: its new state, the plan actions to apply, and what to log and show. */
class AlignResult(
    val state: AlignState,
    val events: List<Evt> = emptyList(),
    val actions: List<PlanAction> = emptyList(),
    val notices: List<AlignNotice> = emptyList(),
)

/**
 * The alignment state machine (FR-06), pure: START, GROUND_CHECK, NEW_MARKERS with LABELS and the rebase, MARKERS and
 * RESIDUAL_CHECK. Anchors, corners and Rebase arrive in Phases 3 and 4.
 */
object AlignmentFlow {
    /** Editing waits until the plan is ALIGNED and has both markers (FR-04, FR-06). */
    fun canEdit(state: AlignState, plan: Plan): Boolean = state.step == AlignStep.Aligned && plan.site.hasMarkers

    fun reduce(state: AlignState, event: AlignEvent, plan: Plan, nowMs: Long): AlignResult =
        when (event) {
            AlignEvent.Start -> start(state, plan)
            AlignEvent.GroundUp -> ground(state, GroundModel.raised(state.groundY))
            AlignEvent.GroundDown -> ground(state, GroundModel.lowered(state.groundY))
            AlignEvent.GroundOk -> groundOk(state, plan, nowMs)
            AlignEvent.GroundCheckAgain -> groundCheckAgain(state)
            is AlignEvent.Pinch -> pinch(state, event.at, event.user, plan, nowMs)
            is AlignEvent.Here -> pinch(state, event.user, null, plan, nowMs)
            AlignEvent.Back -> back(state)
            is AlignEvent.Label -> label(state, event, plan)
            AlignEvent.ResidualTry -> residualTry(state)
            AlignEvent.ResidualUse -> residualUse(state, nowMs)
            AlignEvent.DebugSkip -> debugSkip(state, nowMs)
        }

    private fun start(state: AlignState, plan: Plan): AlignResult {
        val from = if (plan.site.hasMarkers) "markers" else "start"
        val next = AlignState(step = AlignStep.GroundCheck, groundY = state.groundY)
        return AlignResult(next, listOf(Evt("align_started", "from" to from), stepEvt(AlignStep.GroundCheck)))
    }

    private fun ground(state: AlignState, y: Double): AlignResult {
        if (state.step != AlignStep.GroundCheck || y == state.groundY) return AlignResult(state)
        val next = state.copy(groundY = y, transform = state.transform?.copy(groundY = y))
        return AlignResult(next, listOf(Evt("ground_set", "y" to y, "source" to "check")))
    }

    private fun groundOk(state: AlignState, plan: Plan, nowMs: Long): AlignResult {
        if (state.step != AlignStep.GroundCheck) return AlignResult(state)
        if (state.groundCheckFromAligned) {
            return AlignResult(state.copy(step = AlignStep.Aligned, groundCheckFromAligned = false), listOf(stepEvt(AlignStep.Aligned)))
        }
        if (plan.site.hasMarkers) return toStep(state, AlignStep.PinchA(PinchPurpose.MARKERS))
        // A new plan: its frame is the Stage where the user stands (D-07), and the markers come next.
        val fit = TwoPointFit(AlignTransform(0.0, 0.0, 0.0, state.groundY), 0.0)
        val aligned = state.copy(transform = fit.transform, source = AlignSource.START, residualM = 0.0)
        val pinch = AlignStep.PinchA(PinchPurpose.NEW_MARKERS)
        return AlignResult(
            aligned.copy(step = pinch),
            listOf(doneEvt(AlignSource.START, fit), stepEvt(pinch)),
            listOf(PlanAction.TouchAligned(nowMs)),
        )
    }

    private fun groundCheckAgain(state: AlignState): AlignResult {
        if (state.step != AlignStep.Aligned) return AlignResult(state)
        val next = state.copy(step = AlignStep.GroundCheck, groundCheckFromAligned = true)
        return AlignResult(next, listOf(stepEvt(AlignStep.GroundCheck)))
    }

    private fun pinch(state: AlignState, at: Vec2, user: Vec2?, plan: Plan, nowMs: Long): AlignResult {
        val step = state.step
        if (step !is AlignStep.PinchA && step !is AlignStep.PinchB) return AlignResult(state)
        if (user != null && user.distanceTo(at) > AlignConfig.PINCH_MAX_M) {
            return AlignResult(state, notices = listOf(AlignNotice.WALK_CLOSER))
        }
        return when (step) {
            is AlignStep.PinchA -> toStep(state.copy(a = at), AlignStep.PinchB(step.purpose))
            is AlignStep.PinchB ->
                when (step.purpose) {
                    PinchPurpose.MARKERS -> finishMarkers(state.copy(b = at), plan, nowMs)
                    else -> finishNewMarkerPinch(state, at)
                }
            else -> AlignResult(state)
        }
    }

    /** MARKERS: fit the stored markers to the two pinches, checking how far apart they came out. */
    private fun finishMarkers(state: AlignState, plan: Plan, nowMs: Long): AlignResult {
        val markerA = plan.site.marker(MarkerId.A)
        val markerB = plan.site.marker(MarkerId.B)
        val a = state.a
        val b = state.b
        if (markerA == null || markerB == null || a == null || b == null) return AlignResult(state)
        val fit =
            AlignMath.solveTwoPoint(Vec2(markerA.x, markerA.z), Vec2(markerB.x, markerB.z), a, b, state.groundY)
        if (abs(fit.residualM) > AlignConfig.RESIDUAL_WARN_M) {
            return AlignResult(
                state.copy(step = AlignStep.ResidualCheck, pendingFit = fit, residualM = fit.residualM),
                listOf(Evt("align_residual_high", "residual" to fit.residualM), stepEvt(AlignStep.ResidualCheck)),
            )
        }
        return aligned(state, AlignSource.MARKERS, fit, nowMs)
    }

    private fun residualTry(state: AlignState): AlignResult {
        if (state.step != AlignStep.ResidualCheck) return AlignResult(state)
        return toStep(state.copy(a = null, b = null, pendingFit = null), AlignStep.PinchA(PinchPurpose.MARKERS))
    }

    private fun residualUse(state: AlignState, nowMs: Long): AlignResult {
        val fit = state.pendingFit
        if (state.step != AlignStep.ResidualCheck || fit == null) return AlignResult(state)
        return aligned(state, AlignSource.MARKERS, fit, nowMs)
    }

    /** NEW_MARKERS: the separation must be in range; a short pair only gets a notice. */
    private fun finishNewMarkerPinch(state: AlignState, at: Vec2): AlignResult {
        val a = state.a ?: return AlignResult(state)
        val separation = a.distanceTo(at)
        if (separation < AlignConfig.MARKER_MIN_SEP_M) return AlignResult(state, notices = listOf(AlignNotice.MARKERS_CLOSE))
        if (separation > AlignConfig.MARKER_MAX_SEP_M) return AlignResult(state, notices = listOf(AlignNotice.MARKERS_FAR))
        val next = toStep(state.copy(b = at), AlignStep.Labels(MarkerId.A))
        val notices = if (separation < AlignConfig.MARKER_GOOD_SEP_M) listOf(AlignNotice.MARKERS_SHORT) else emptyList()
        return AlignResult(next.state, next.events, notices = notices)
    }

    private fun label(state: AlignState, event: AlignEvent.Label, plan: Plan): AlignResult {
        val step = state.step as? AlignStep.Labels ?: return AlignResult(state)
        val text = event.label.trim()
        if (text.isEmpty()) return AlignResult(state)
        val labelled = if (event.marker == MarkerId.A) state.copy(labelA = text) else state.copy(labelB = text)
        if (event.marker != step.marker) return AlignResult(labelled)
        return if (step.marker == MarkerId.A) toStep(labelled, AlignStep.Labels(MarkerId.B)) else finishNewMarkers(labelled, plan)
    }

    /**
     * Both labels chosen. An empty plan rebases: A becomes the origin and +X points at B (D-07), so the snap grid lines up
     * with the markers. Otherwise the markers land where they are in the current plan frame.
     */
    private fun finishNewMarkers(state: AlignState, plan: Plan): AlignResult {
        val a = state.a
        val b = state.b
        val labelA = state.labelA
        val labelB = state.labelB
        val transform = state.transform
        if (a == null || b == null || labelA == null || labelB == null || transform == null) return AlignResult(state)
        val done = state.copy(step = AlignStep.Aligned, a = null, b = null, labelA = null, labelB = null)
        if (!plan.isEmpty) {
            val action = PlanAction.SetMarkers(AlignMath.toPlan(transform, a), labelA, AlignMath.toPlan(transform, b), labelB)
            return AlignResult(done, listOf(stepEvt(AlignStep.Aligned)), listOf(action))
        }
        val psi = Angles.normalize(Math.toDegrees(atan2(b.z - a.z, b.x - a.x)))
        val rebased = TwoPointFit(AlignTransform(psi, a.x, a.z, state.groundY), 0.0)
        val action = PlanAction.SetMarkers(Vec2.ZERO, labelA, Vec2(a.distanceTo(b), 0.0), labelB)
        return AlignResult(
            done.copy(transform = rebased.transform, source = AlignSource.START, residualM = 0.0),
            listOf(doneEvt(AlignSource.START, rebased), stepEvt(AlignStep.Aligned)),
            listOf(action),
        )
    }

    private fun back(state: AlignState): AlignResult =
        when (val step = state.step) {
            is AlignStep.PinchA -> toStep(state.copy(a = null), AlignStep.GroundCheck)
            is AlignStep.PinchB -> toStep(state.copy(a = null), AlignStep.PinchA(step.purpose))
            is AlignStep.Labels ->
                if (step.marker == MarkerId.B) {
                    toStep(state, AlignStep.Labels(MarkerId.A))
                } else {
                    toStep(state.copy(b = null), AlignStep.PinchB(PinchPurpose.NEW_MARKERS))
                }
            else -> AlignResult(state)
        }

    private fun debugSkip(state: AlignState, nowMs: Long): AlignResult {
        val fit = TwoPointFit(AlignTransform(0.0, 0.0, 0.0, state.groundY), 0.0)
        val next = state.copy(step = AlignStep.Aligned, transform = fit.transform, source = AlignSource.START, residualM = 0.0)
        val markers = PlanAction.SetMarkers(Vec2.ZERO, DEBUG_LABEL_A, Vec2(DEBUG_SEPARATION_M, 0.0), DEBUG_LABEL_B)
        return AlignResult(
            next,
            listOf(doneEvt(AlignSource.START, fit), stepEvt(AlignStep.Aligned)),
            listOf(markers, PlanAction.TouchAligned(nowMs)),
        )
    }

    private fun aligned(state: AlignState, source: AlignSource, fit: TwoPointFit, nowMs: Long): AlignResult {
        val next =
            state.copy(
                step = AlignStep.Aligned,
                transform = fit.transform,
                source = source,
                residualM = fit.residualM,
                a = null,
                b = null,
                pendingFit = null,
                stale = false,
            )
        return AlignResult(next, listOf(doneEvt(source, fit), stepEvt(AlignStep.Aligned)), listOf(PlanAction.TouchAligned(nowMs)))
    }

    private fun toStep(state: AlignState, step: AlignStep): AlignResult =
        AlignResult(state.copy(step = step), listOf(stepEvt(step)))

    private fun doneEvt(source: AlignSource, fit: TwoPointFit) =
        Evt(
            "align_done",
            "source" to source,
            "psi" to fit.transform.psiDeg,
            "tx" to fit.transform.tx,
            "tz" to fit.transform.tz,
            "residual" to fit.residualM,
        )

    private fun stepEvt(step: AlignStep): Evt =
        when (step) {
            AlignStep.NotStarted -> Evt("align_step", "step" to "NOT_STARTED", "purpose" to null)
            AlignStep.GroundCheck -> Evt("align_step", "step" to "GROUND_CHECK", "purpose" to null)
            is AlignStep.PinchA -> Evt("align_step", "step" to "PINCH_A", "purpose" to step.purpose)
            is AlignStep.PinchB -> Evt("align_step", "step" to "PINCH_B", "purpose" to step.purpose)
            is AlignStep.Labels -> Evt("align_step", "step" to "LABELS", "purpose" to step.marker)
            AlignStep.ResidualCheck -> Evt("align_step", "step" to "RESIDUAL_CHECK", "purpose" to null)
            AlignStep.Aligned -> Evt("align_step", "step" to "ALIGNED", "purpose" to null)
        }

    private const val DEBUG_LABEL_A = "Debug A"
    private const val DEBUG_LABEL_B = "Debug B"
    private const val DEBUG_SEPARATION_M = 5.0
}
