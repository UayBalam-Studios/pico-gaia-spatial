package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.config.AlignConfig
import com.uaybalam.gaia.core.config.PlotConfig
import com.uaybalam.gaia.core.editor.BoundaryEdit
import com.uaybalam.gaia.core.editor.BoundaryEditor
import com.uaybalam.gaia.core.editor.Snap
import com.uaybalam.gaia.core.geom.Angles
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.geom.edgeLength
import com.uaybalam.gaia.core.log.Evt
import com.uaybalam.gaia.core.plan.Corners
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.plan.PlanAction
import com.uaybalam.gaia.core.plan.Plot
import com.uaybalam.gaia.core.plan.PlotShape
import com.uaybalam.gaia.core.plan.PlotSource
import com.uaybalam.gaia.core.plan.Rejection
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.max

/** What the user did during alignment (FR-06, UI-18). Points are Stage meters. */
sealed interface AlignEvent {
    /** A garden visit begins. [anchorsAvailable] is whether this headset's anchor store can be used (FR-07). */
    data class Start(val anchorsAvailable: Boolean = false) : AlignEvent

    /** What a load found by its deadline. [reason] says why it found nothing, when it knows. */
    data class AnchorsLoaded(val token: Int, val poses: Map<MarkerId, AnchorPose>, val reason: String? = null) : AlignEvent

    /** "Pinch my markers instead", during the load. */
    data object PinchInstead : AlignEvent

    /** The Site panel's Re-align with markers. */
    data object RealignMarkers : AlignEvent

    /** The Site panel's Change markers. */
    data object ChangeMarkers : AlignEvent

    /** The Site panel's Re-align by two corners. */
    data object RealignCorners : AlignEvent

    /** The Boundary panel's Fit boundary to two corners. */
    data object FitBoundary : AlignEvent

    /** The corner list, or DBG `corners`: the corners to pinch first and second, by index (UI-18). */
    data class PickCorners(val i: Int, val j: Int) : AlignEvent

    /** The side offer's Update side (FR-18). */
    data object SideUpdate : AlignEvent

    /** The side offer's Keep (FR-18). */
    data object SideKeep : AlignEvent

    /** Cancel in a step started from ALIGNED. */
    data object Cancel : AlignEvent

    /** The Stage frame may have moved: a recenter, or coming back from the background (FR-06, FR-30). */
    data class Rebase(val reason: String, val anchorsAvailable: Boolean = false) : AlignEvent

    /** The anchors' current poses, while ALIGNED(ANCHORS) and only if their transforms update live (FR-07). */
    data class Refresh(val poses: Map<MarkerId, AnchorPose>) : AlignEvent

    /** DBG `align_identity`: ALIGNED(MARKERS) with ψ 0 and t (0, 0), keeping the plan's markers. */
    data object DebugIdentity : AlignEvent

    data object GroundUp : AlignEvent

    data object GroundDown : AlignEvent

    data object GroundOk : AlignEvent

    /** The Site panel's Ground check. */
    data object GroundCheckAgain : AlignEvent

    /**
     * The visit's first head pose, at [headY] in Stage meters. If the head isn't a plausible height above the floor, the Stage's
     * origin isn't at the user's feet, and the floor moves under the head (`GroundModel.fromHead`).
     */
    data class HeadHeight(val headY: Double) : AlignEvent

    /**
     * A tap on the ground, by any standard spatial input (a look and a pinch, or a controller's ray): the spot, up to
     * [AlignConfig.RAY_PINCH_MAX_M] from the user. [user] is the user's ground point, or null without a head pose (no distance gate,
     * FR-30).
     */
    data class Pinch(val at: Vec2, val user: Vec2?) : AlignEvent

    /** "Here, at my feet": DBG `here` only; the dock has no button for it since the headset feedback. */
    data class Here(val user: Vec2) : AlignEvent

    data object Back : AlignEvent

    data class Label(val marker: MarkerId, val label: String) : AlignEvent

    /** DBG `align_skip`: ALIGNED(START) at identity, with markers at (0, 0) and (5, 0). */
    data object DebugSkip : AlignEvent
}

/**
 * A notice the flow asks for (UI-22). [MARKERS_OFF] and [CORNERS_OFF]: the taps missed the plan by a little and were used anyway;
 * [MARKERS_RETRY] and [CORNERS_RETRY]: they missed by too much, so the steps start again (headset feedback, 2026-11-27).
 */
enum class AlignNotice {
    AIM_CLOSER,
    MARKERS_CLOSE,
    MARKERS_FAR,
    MARKERS_SHORT,
    MARKERS_OFF,
    MARKERS_RETRY,
    CORNERS_OFF,
    CORNERS_RETRY,
    BOUNDARY_CROSS,
    BOUNDARY_SMALL,
    BOUNDARY_LARGE,
}

/** What the flow asks the anchor store for (FR-07). The flow is pure, so `GardenSession` runs these. */
sealed interface AnchorRequest {
    /** Load [ids], and answer with [AlignEvent.AnchorsLoaded] carrying [token]. */
    data class Load(val token: Int, val ids: Map<MarkerId, String>) : AnchorRequest

    /** Remove the plan's [old] anchors, then create both at their markers. */
    data class ReplaceBoth(val old: Map<MarkerId, String>) : AnchorRequest

    /** Create the one anchor that didn't load. */
    data class CreateMissing(val marker: MarkerId) : AnchorRequest
}

/** The flow's answer: its new state, the plan actions to apply, what to log and show, and what to ask of the anchors. */
class AlignResult(
    val state: AlignState,
    val events: List<Evt> = emptyList(),
    val actions: List<PlanAction> = emptyList(),
    val notices: List<AlignNotice> = emptyList(),
    val anchors: AnchorRequest? = null,
)

/**
 * The alignment state machine (FR-06, FR-18), pure: START, LOADING_ANCHORS with ANCHOR_ONE, GROUND_CHECK, NEW_MARKERS with LABELS
 * and the rebase, MARKERS, CORNERS with the side offer, FIT, Re-align, Change markers and Rebase. Two taps that miss the plan
 * aren't a question any more (headset feedback, 2026-11-27): a small miss is used with a notice, a large one starts the taps again.
 */
object AlignmentFlow {
    /** Editing waits until the plan is ALIGNED and has both markers (FR-04, FR-06). */
    fun canEdit(state: AlignState, plan: Plan): Boolean = state.step == AlignStep.Aligned && plan.site.hasMarkers

    /** [cornerLabel] turns a corner's letter into the label a marker set from it gets, from `strings.xml` in the app (UI-24). */
    fun reduce(
        state: AlignState,
        event: AlignEvent,
        plan: Plan,
        nowMs: Long,
        cornerLabel: (String) -> String = { "Corner $it" },
    ): AlignResult =
        when (event) {
            is AlignEvent.Start -> start(state, event, plan, nowMs)
            is AlignEvent.AnchorsLoaded -> anchorsLoaded(state, event, plan, nowMs)
            AlignEvent.PinchInstead -> pinchInstead(state)
            AlignEvent.RealignMarkers -> realign(state, plan, PinchPurpose.MARKERS)
            AlignEvent.ChangeMarkers -> realign(state, plan, PinchPurpose.NEW_MARKERS)
            AlignEvent.RealignCorners -> realignByCorners(state, plan, PinchPurpose.CORNERS)
            AlignEvent.FitBoundary -> realignByCorners(state, plan, PinchPurpose.FIT)
            is AlignEvent.PickCorners -> pickCorners(state, event, plan)
            AlignEvent.SideUpdate -> sideUpdate(state, plan, nowMs, cornerLabel)
            AlignEvent.SideKeep -> sideKeep(state, plan, nowMs, cornerLabel)
            AlignEvent.Cancel -> cancel(state)
            is AlignEvent.Rebase -> rebase(state, event, plan, nowMs)
            is AlignEvent.Refresh -> refresh(state, event, plan)
            AlignEvent.DebugIdentity -> debugIdentity(state, nowMs)
            AlignEvent.GroundUp -> ground(state, GroundModel.raised(state.groundY, state.groundBase))
            AlignEvent.GroundDown -> ground(state, GroundModel.lowered(state.groundY, state.groundBase))
            is AlignEvent.HeadHeight -> headHeight(state, event.headY)
            AlignEvent.GroundOk -> groundOk(state, plan, nowMs)
            AlignEvent.GroundCheckAgain -> groundCheckAgain(state)
            is AlignEvent.Pinch -> pinch(state, event.at, event.user, plan, nowMs, cornerLabel)
            is AlignEvent.Here -> pinch(state, event.user, null, plan, nowMs, cornerLabel)
            AlignEvent.Back -> back(state)
            is AlignEvent.Label -> label(state, event, plan)
            AlignEvent.DebugSkip -> debugSkip(state, nowMs)
        }

    private fun start(state: AlignState, event: AlignEvent.Start, plan: Plan, nowMs: Long): AlignResult {
        val fresh = AlignState(groundY = state.groundY, groundBase = state.groundBase, loadToken = state.loadToken)
        val ids = anchorIds(plan)
        if (event.anchorsAvailable && plan.site.hasMarkers && ids.isNotEmpty()) {
            val loading = load(fresh, ids, nowMs)
            return AlignResult(loading.state, listOf(Evt("align_started", "from" to "anchors")) + loading.events, anchors = loading.anchors)
        }
        val from =
            when {
                plan.site.hasMarkers -> "markers"
                plan.plot.hasBoundary -> "corners"
                else -> "start"
            }
        val next = fresh.copy(step = AlignStep.GroundCheck)
        return AlignResult(next, listOf(Evt("align_started", "from" to from), stepEvt(AlignStep.GroundCheck)))
    }

    private fun anchorIds(plan: Plan): Map<MarkerId, String> =
        plan.site.markers.mapNotNull { marker -> marker.anchorId?.let { marker.id to it } }.toMap()

    /** Starts a load with a new deadline. Any answer to an earlier one no longer counts. */
    private fun load(state: AlignState, ids: Map<MarkerId, String>, nowMs: Long): AlignResult {
        val token = state.loadToken + 1
        val next = state.copy(step = AlignStep.LoadingAnchors, loadToken = token, loadStartedAtMs = nowMs)
        return AlignResult(
            next,
            listOf(stepEvt(AlignStep.LoadingAnchors), Evt("anchors_load_started", "count" to ids.size)),
            anchors = AnchorRequest.Load(token, ids),
        )
    }

    /** FR-06: both anchors → ANCHORS, one → ANCHOR_ONE and FR-07 re-creates the other, none → pinch the markers. */
    private fun anchorsLoaded(state: AlignState, event: AlignEvent.AnchorsLoaded, plan: Plan, nowMs: Long): AlignResult {
        if (state.step != AlignStep.LoadingAnchors || event.token != state.loadToken) return AlignResult(state)
        val markerA = plan.site.marker(MarkerId.A)
        val markerB = plan.site.marker(MarkerId.B)
        if (markerA == null || markerB == null) return loadFailed(state, event.reason ?: REASON_NONE, emptyList())
        val perMarker = anchorIds(plan).keys.map { Evt("anchor_loaded", "marker" to it, "ok" to (it in event.poses)) }
        if (event.poses.isEmpty()) return loadFailed(state, event.reason ?: REASON_NONE, perMarker)
        val planA = Vec2(markerA.x, markerA.z)
        val planB = Vec2(markerB.x, markerB.z)
        val loaded = perMarker + Evt("anchors_loaded", "count" to event.poses.size, "ms" to nowMs - state.loadStartedAtMs)
        val poseA = event.poses[MarkerId.A]
        val poseB = event.poses[MarkerId.B]
        if (poseA != null && poseB != null) {
            val fit = solveBoth(planA, planB, poseA, poseB)
            val result = aligned(state.copy(anchorPoses = event.poses), AlignSource.ANCHORS, fit, nowMs)
            return AlignResult(result.state, loaded + groundEvt(fit.transform.groundY) + result.events, result.actions)
        }
        val which = if (poseA != null) MarkerId.A else MarkerId.B
        val pose = (poseA ?: poseB)!!
        val transform =
            AlignMath.solveOneAnchor(which, planA, planB, Vec2(pose.x, pose.z), Vec2(pose.axisX, pose.axisZ), pose.y)
        val result = aligned(state.copy(anchorPoses = event.poses), AlignSource.ANCHOR_ONE, TwoPointFit(transform, 0.0), nowMs)
        val missing = if (which == MarkerId.A) MarkerId.B else MarkerId.A
        return AlignResult(
            result.state,
            loaded + groundEvt(pose.y) + result.events,
            result.actions,
            anchors = AnchorRequest.CreateMissing(missing),
        )
    }

    private fun solveBoth(planA: Vec2, planB: Vec2, poseA: AnchorPose, poseB: AnchorPose): TwoPointFit =
        AlignMath.solveTwoPoint(planA, planB, Vec2(poseA.x, poseA.z), Vec2(poseB.x, poseB.z), (poseA.y + poseB.y) / 2)

    private fun groundEvt(y: Double) = Evt("ground_set", "y" to y, "source" to "anchors")

    /** Nothing found: a first load goes on to pinching, and a Rebase's reload leaves the alignment in place, stale. */
    private fun loadFailed(state: AlignState, reason: String, perMarker: List<Evt>): AlignResult {
        val failed = perMarker + Evt("anchors_load_failed", "reason" to reason)
        val rebase = state.rebaseReason
        if (rebase != null) {
            val next = state.copy(step = AlignStep.Aligned, stale = true, rebaseReason = null)
            return AlignResult(next, failed + Evt("align_stale", "reason" to rebase) + stepEvt(AlignStep.Aligned))
        }
        return AlignResult(state.copy(step = AlignStep.GroundCheck), failed + stepEvt(AlignStep.GroundCheck))
    }

    private fun pinchInstead(state: AlignState): AlignResult {
        if (state.step != AlignStep.LoadingAnchors) return AlignResult(state)
        if (state.rebaseReason != null) {
            return toStep(state.copy(rebaseReason = null, fromAligned = true), AlignStep.PinchA(PinchPurpose.MARKERS))
        }
        return toStep(state, AlignStep.GroundCheck)
    }

    /** Re-align with markers, or Change markers: only from ALIGNED, and the plan stays shown meanwhile (FR-06). */
    private fun realign(state: AlignState, plan: Plan, purpose: PinchPurpose): AlignResult {
        if (state.step != AlignStep.Aligned || !plan.site.hasMarkers) return AlignResult(state)
        return toStep(cleared(state).copy(fromAligned = true), AlignStep.PinchA(purpose))
    }

    /** Re-align by two corners, or Fit boundary to two corners: from ALIGNED, starting from FR-06's default pair. */
    private fun realignByCorners(state: AlignState, plan: Plan, purpose: PinchPurpose): AlignResult {
        if (!plan.plot.hasBoundary) return AlignResult(state)
        val pair = Corners.defaultPair(plan.plot.vertices)
        return realign(state.copy(cornerI = pair.i, cornerJ = pair.j), plan, purpose)
    }

    /** Changing the first corner after its pinch means pinching it again; changing the second doesn't. */
    private fun pickCorners(state: AlignState, event: AlignEvent.PickCorners, plan: Plan): AlignResult {
        val step = state.step
        val purpose = (step as? AlignStep.PinchA)?.purpose ?: (step as? AlignStep.PinchB)?.purpose ?: return AlignResult(state)
        if (purpose != PinchPurpose.CORNERS && purpose != PinchPurpose.FIT) return AlignResult(state)
        if (!Corners.canPair(plan.plot.vertices, event.i, event.j)) return AlignResult(state)
        val picked = state.copy(cornerI = event.i, cornerJ = event.j)
        if (step is AlignStep.PinchB && event.i != state.cornerI) return toStep(picked.copy(a = null), AlignStep.PinchA(purpose))
        return AlignResult(picked)
    }

    private fun cancel(state: AlignState): AlignResult {
        if (!state.fromAligned) return AlignResult(state)
        return toStep(cleared(state).copy(fromAligned = false), AlignStep.Aligned)
    }

    /** The stored points belong to the old Stage frame, so a Rebase discards them. */
    private fun rebase(state: AlignState, event: AlignEvent.Rebase, plan: Plan, nowMs: Long): AlignResult =
        when (val step = state.step) {
            AlignStep.Aligned -> rebaseAligned(state, event, plan, nowMs)
            AlignStep.LoadingAnchors -> load(state, anchorIds(plan), nowMs)
            is AlignStep.PinchA -> toStep(cleared(state), AlignStep.PinchA(step.purpose))
            is AlignStep.PinchB -> toStep(cleared(state), AlignStep.PinchA(step.purpose))
            is AlignStep.Labels -> toStep(cleared(state), AlignStep.PinchA(PinchPurpose.NEW_MARKERS))
            AlignStep.SideOffer -> toStep(cleared(state), AlignStep.PinchA(PinchPurpose.CORNERS))
            AlignStep.GroundCheck, AlignStep.NotStarted -> AlignResult(state)
        }

    private fun rebaseAligned(state: AlignState, event: AlignEvent.Rebase, plan: Plan, nowMs: Long): AlignResult {
        val ids = anchorIds(plan)
        val fromAnchors = state.source == AlignSource.ANCHORS || state.source == AlignSource.ANCHOR_ONE
        if (fromAnchors && event.anchorsAvailable && ids.isNotEmpty()) {
            return load(state.copy(rebaseReason = event.reason), ids, nowMs)
        }
        return AlignResult(state.copy(stale = true), listOf(Evt("align_stale", "reason" to event.reason)))
    }

    /** FR-07: re-solves when an anchor has moved or turned by more than its epsilon since the last solve. */
    private fun refresh(state: AlignState, event: AlignEvent.Refresh, plan: Plan): AlignResult {
        if (state.step != AlignStep.Aligned || state.source != AlignSource.ANCHORS) return AlignResult(state)
        val markerA = plan.site.marker(MarkerId.A) ?: return AlignResult(state)
        val markerB = plan.site.marker(MarkerId.B) ?: return AlignResult(state)
        val poseA = event.poses[MarkerId.A] ?: return AlignResult(state)
        val poseB = event.poses[MarkerId.B] ?: return AlignResult(state)
        val lastA = state.anchorPoses[MarkerId.A] ?: return AlignResult(state)
        val lastB = state.anchorPoses[MarkerId.B] ?: return AlignResult(state)
        val moved = max(distance(poseA, lastA), distance(poseB, lastB))
        val turned = max(turn(poseA, lastA), turn(poseB, lastB))
        if (moved <= AlignConfig.ANCHOR_MOVE_EPS_M && turned <= AlignConfig.ANCHOR_TURN_EPS_DEG) return AlignResult(state)
        val fit = solveBoth(Vec2(markerA.x, markerA.z), Vec2(markerB.x, markerB.z), poseA, poseB)
        val next =
            state.copy(
                transform = fit.transform,
                groundY = fit.transform.groundY,
                residualM = fit.residualM,
                anchorPoses = event.poses,
            )
        return AlignResult(next, listOf(Evt("align_refreshed", "dpos" to moved)))
    }

    private fun distance(a: AnchorPose, b: AnchorPose): Double = Vec2(a.x, a.z).distanceTo(Vec2(b.x, b.z))

    private fun turn(a: AnchorPose, b: AnchorPose): Double =
        Angles.between(AlignMath.headingOf(a.axisX, a.axisZ), AlignMath.headingOf(b.axisX, b.axisZ))

    private fun debugIdentity(state: AlignState, nowMs: Long): AlignResult =
        aligned(state, AlignSource.MARKERS, TwoPointFit(AlignTransform(0.0, 0.0, 0.0, state.groundY), 0.0), nowMs)

    private fun cleared(state: AlignState): AlignState =
        state.copy(a = null, b = null, labelA = null, labelB = null, pendingFit = null, sideEdge = null)

    private fun ground(state: AlignState, y: Double): AlignResult {
        if (state.step != AlignStep.GroundCheck || y == state.groundY) return AlignResult(state)
        val next = state.copy(groundY = y, transform = state.transform?.copy(groundY = y))
        return AlignResult(next, listOf(Evt("ground_set", "y" to y, "source" to "check")))
    }

    /**
     * A floor the head isn't a plausible height above moves under the head, in any step, and the ground check moves it from there.
     * An alignment from anchors keeps the anchors' floor.
     */
    private fun headHeight(state: AlignState, headY: Double): AlignResult {
        if (state.source == AlignSource.ANCHORS || state.source == AlignSource.ANCHOR_ONE) return AlignResult(state)
        val y = GroundModel.fromHead(headY, state.groundY) ?: return AlignResult(state)
        val next = state.copy(groundY = y, groundBase = y, transform = state.transform?.copy(groundY = y))
        return AlignResult(next, listOf(Evt("ground_set", "y" to y, "source" to "head", "eye" to headY - state.groundY)))
    }

    private fun groundOk(state: AlignState, plan: Plan, nowMs: Long): AlignResult {
        if (state.step != AlignStep.GroundCheck) return AlignResult(state)
        if (state.groundCheckFromAligned) {
            return AlignResult(state.copy(step = AlignStep.Aligned, groundCheckFromAligned = false), listOf(stepEvt(AlignStep.Aligned)))
        }
        if (plan.site.hasMarkers) return toStep(state, AlignStep.PinchA(PinchPurpose.MARKERS))
        if (plan.plot.hasBoundary) {
            // A plot typed indoors: "Place your plot" (F7).
            val pair = Corners.defaultPair(plan.plot.vertices)
            return toStep(state.copy(cornerI = pair.i, cornerJ = pair.j), AlignStep.PinchA(PinchPurpose.CORNERS))
        }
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

    /** A tap reaches the spot from where the user stands, up to [AlignConfig.RAY_PINCH_MAX_M], whatever made it (F3, F6). */
    private fun pinch(
        state: AlignState,
        at: Vec2,
        user: Vec2?,
        plan: Plan,
        nowMs: Long,
        cornerLabel: (String) -> String,
    ): AlignResult {
        val step = state.step
        if (step !is AlignStep.PinchA && step !is AlignStep.PinchB) return AlignResult(state)
        if (user != null && user.distanceTo(at) > AlignConfig.RAY_PINCH_MAX_M) {
            return AlignResult(state, notices = listOf(AlignNotice.AIM_CLOSER))
        }
        return when (step) {
            is AlignStep.PinchA -> toStep(state.copy(a = at), AlignStep.PinchB(step.purpose))
            is AlignStep.PinchB ->
                when (step.purpose) {
                    PinchPurpose.MARKERS -> finishMarkers(state.copy(b = at), plan, nowMs)
                    PinchPurpose.NEW_MARKERS -> finishNewMarkerPinch(state, at)
                    PinchPurpose.CORNERS -> finishCorners(state.copy(b = at), plan, nowMs, cornerLabel)
                    PinchPurpose.FIT -> finishFit(state.copy(b = at), plan)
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
        val miss = abs(fit.residualM)
        if (miss > AlignConfig.RESIDUAL_RETRY_M) return retry(state, PinchPurpose.MARKERS, fit, emptyList(), AlignNotice.MARKERS_RETRY)
        val done = replacingAnchors(aligned(state, AlignSource.MARKERS, fit, nowMs), plan)
        if (miss <= AlignConfig.RESIDUAL_WARN_M) return done
        return withNotice(done, residualEvt(fit, used = true), AlignNotice.MARKERS_OFF)
    }

    /** Taps too far off the plan to use: the steps start again at the first one, with a notice saying why. */
    private fun retry(state: AlignState, purpose: PinchPurpose, fit: TwoPointFit, before: List<Evt>, notice: AlignNotice): AlignResult {
        val again = toStep(state.copy(a = null, b = null, pendingFit = null), AlignStep.PinchA(purpose))
        return AlignResult(again.state, before + residualEvt(fit, used = false) + again.events, notices = listOf(notice))
    }

    private fun residualEvt(fit: TwoPointFit, used: Boolean) =
        Evt("align_residual_high", "residual" to fit.residualM, "action" to if (used) "used" else "retry")

    /** [result] with [first] logged before its own events and [notice] shown. */
    private fun withNotice(result: AlignResult, first: Evt, notice: AlignNotice): AlignResult =
        AlignResult(result.state, listOf(first) + result.events, result.actions, result.notices + notice, result.anchors)

    /** FR-07: a pinched alignment puts new anchors where the markers really are. */
    private fun replacingAnchors(result: AlignResult, plan: Plan): AlignResult =
        AlignResult(result.state, result.events, result.actions, result.notices, AnchorRequest.ReplaceBoth(anchorIds(plan)))

    /**
     * CORNERS (FR-06, FR-18): fit the two corners to the two pinches. Adjacent corners that measure differently get the side
     * offer. Non-adjacent ones a little off are used with a notice, and far off start the taps again, since nothing else can tell
     * which side is off.
     */
    private fun finishCorners(state: AlignState, plan: Plan, nowMs: Long, cornerLabel: (String) -> String): AlignResult {
        val a = state.a
        val b = state.b
        val vertices = plan.plot.vertices
        val planA = vertices.getOrNull(state.cornerI)
        val planB = vertices.getOrNull(state.cornerJ)
        if (a == null || b == null || planA == null || planB == null) return AlignResult(state)
        val fit = AlignMath.solveTwoPoint(planA, planB, a, b, state.groundY)
        val matched = Evt("corners_matched", "i" to state.cornerI, "j" to state.cornerJ, "residual" to fit.residualM)
        val edge = Corners.edgeBetween(state.cornerI, state.cornerJ, vertices.size)
        if (edge != null && abs(fit.residualM) >= AlignConfig.SIDE_OFFER_MIN_M) {
            val next = state.copy(step = AlignStep.SideOffer, pendingFit = fit, residualM = fit.residualM, sideEdge = edge)
            return AlignResult(next, listOf(matched, stepEvt(AlignStep.SideOffer)))
        }
        val miss = abs(fit.residualM)
        if (edge == null && miss > AlignConfig.RESIDUAL_RETRY_M) {
            return retry(state, PinchPurpose.CORNERS, fit, listOf(matched), AlignNotice.CORNERS_RETRY)
        }
        val done = cornersAligned(state, fit, plan, plan.plot, nowMs, cornerLabel)
        if (edge == null && miss > AlignConfig.RESIDUAL_WARN_M) {
            val noticed = withNotice(done, residualEvt(fit, used = true), AlignNotice.CORNERS_OFF)
            return AlignResult(noticed.state, listOf(matched) + noticed.events, noticed.actions, noticed.notices, noticed.anchors)
        }
        return AlignResult(done.state, listOf(matched) + done.events, done.actions, done.notices, done.anchors)
    }

    /**
     * ALIGNED(CORNERS), with [plot] the boundary as it now stands. A plan with markers keeps their plan positions and gets new
     * anchors. One without takes them from these corners, or, when they can't be markers, goes on to pick two landmarks. In that
     * case nothing rebases, because a boundary is already in the plan's frame.
     */
    private fun cornersAligned(
        state: AlignState,
        fit: TwoPointFit,
        plan: Plan,
        plot: Plot,
        nowMs: Long,
        cornerLabel: (String) -> String,
    ): AlignResult {
        val done = aligned(cleared(state), AlignSource.CORNERS, fit, nowMs)
        if (plan.site.hasMarkers) return replacingAnchors(done, plan)
        val cornerA = plot.vertices[state.cornerI]
        val cornerB = plot.vertices[state.cornerJ]
        val separation = cornerA.distanceTo(cornerB)
        if (separation < AlignConfig.MARKER_MIN_SEP_M || separation > AlignConfig.MARKER_MAX_SEP_M) {
            val pinch = AlignStep.PinchA(PinchPurpose.NEW_MARKERS)
            return AlignResult(done.state.copy(step = pinch), done.events.dropLast(1) + stepEvt(pinch), done.actions)
        }
        val markers =
            PlanAction.SetMarkers(
                cornerA,
                cornerLabel(Corners.letter(state.cornerI)),
                cornerB,
                cornerLabel(Corners.letter(state.cornerJ)),
            )
        return AlignResult(done.state, done.events, listOf(markers) + done.actions, anchors = AnchorRequest.ReplaceBoth(emptyMap()))
    }

    private fun sideKeep(state: AlignState, plan: Plan, nowMs: Long, cornerLabel: (String) -> String): AlignResult {
        val fit = state.pendingFit
        if (state.step != AlignStep.SideOffer || fit == null) return AlignResult(state)
        return cornersAligned(state, fit, plan, plan.plot, nowMs, cornerLabel)
    }

    /**
     * Update side (FR-18): the side becomes what was measured, the same pinches fit again (residual 0), and markers set from these
     * corners move with them. An update the boundary can't take leaves the offer up, with the reason.
     */
    private fun sideUpdate(state: AlignState, plan: Plan, nowMs: Long, cornerLabel: (String) -> String): AlignResult {
        val a = state.a
        val b = state.b
        val edge = state.sideEdge
        if (state.step != AlignStep.SideOffer || a == null || b == null || edge == null) return AlignResult(state)
        val measured = Snap.snap(a.distanceTo(b), PlotConfig.RECT_ROUND_M)
        val action = sideAction(plan.plot, edge, measured)
        val edit =
            when (action) {
                is PlanAction.SetRect -> BoundaryEditor.setRect(plan.plot, action.w, action.d, action.source)
                else -> BoundaryEditor.setEdgeLength(plan.plot, edge, measured)
            }
        val plot =
            when (edit) {
                is BoundaryEdit.Refused -> return AlignResult(state, notices = listOf(noticeFor(edit.rejection)))
                is BoundaryEdit.Done -> edit.plot
            }
        val fit = AlignMath.solveTwoPoint(plot.vertices[state.cornerI], plot.vertices[state.cornerJ], a, b, state.groundY)
        val updated = Evt("side_updated", "edge" to edge, "from" to plan.plot.vertices.edgeLength(edge), "to" to measured)
        val done = cornersAligned(state, fit, plan, plot, nowMs, cornerLabel)
        val moved = if (plan.site.hasMarkers) movedMarkers(state, plan, plot) else null
        return AlignResult(
            done.state,
            listOf(updated) + done.events,
            listOfNotNull(action, moved) + done.actions,
            done.notices,
            done.anchors,
        )
    }

    /** A rectangle stays one when it can, but one a Fit has turned would be turned back by `SetRect`, so it goes side by side. */
    private fun sideAction(plot: Plot, edge: Int, measured: Double): PlanAction {
        val v = plot.vertices
        val squareToPlan =
            plot.shape == PlotShape.RECT && abs(v[0].z - v[1].z) <= AXIS_EPS && abs(v[1].x - v[2].x) <= AXIS_EPS
        if (!squareToPlan) return PlanAction.SetEdgeLength(edge, measured)
        return if (edge % 2 == 0) {
            PlanAction.SetRect(measured, v.edgeLength(1), PlotSource.EDITED)
        } else {
            PlanAction.SetRect(v.edgeLength(0), measured, PlotSource.EDITED)
        }
    }

    /** The markers that sat on these two corners go where the corners went. */
    private fun movedMarkers(state: AlignState, plan: Plan, plot: Plot): PlanAction? {
        val markerA = plan.site.marker(MarkerId.A) ?: return null
        val markerB = plan.site.marker(MarkerId.B) ?: return null
        val pairs = listOf(plan.plot.vertices[state.cornerI] to plot.vertices[state.cornerI], plan.plot.vertices[state.cornerJ] to plot.vertices[state.cornerJ])
        val a = Vec2(markerA.x, markerA.z)
        val b = Vec2(markerB.x, markerB.z)
        val nextA = pairs.firstOrNull { it.first.distanceTo(a) <= MARKER_ON_CORNER_M }?.second ?: a
        val nextB = pairs.firstOrNull { it.first.distanceTo(b) <= MARKER_ON_CORNER_M }?.second ?: b
        if (nextA == a && nextB == b) return null
        return PlanAction.SetMarkers(nextA, markerA.label, nextB, markerB.label)
    }

    /** FIT (FR-18): only the boundary moves onto the two pinches; the alignment, items and markers stay. */
    private fun finishFit(state: AlignState, plan: Plan): AlignResult {
        val a = state.a
        val b = state.b
        val transform = state.transform
        val vertices = plan.plot.vertices
        val cornerA = vertices.getOrNull(state.cornerI)
        val cornerB = vertices.getOrNull(state.cornerJ)
        if (a == null || b == null || transform == null || cornerA == null || cornerB == null) return AlignResult(state)
        val fit = AlignMath.solveTwoPoint(cornerA, cornerB, AlignMath.toPlan(transform, a), AlignMath.toPlan(transform, b))
        val moved = PlanAction.TransformBoundary(fit.transform.psiDeg, fit.transform.tx, fit.transform.tz)
        val fitted = Evt("boundary_fitted", "psi" to fit.transform.psiDeg, "residual" to fit.residualM)
        val next = cleared(state).copy(step = AlignStep.Aligned, fromAligned = false)
        return AlignResult(next, listOf(fitted, stepEvt(AlignStep.Aligned)), listOf(moved))
    }

    private fun noticeFor(rejection: Rejection): AlignNotice =
        when (rejection) {
            Rejection.BOUNDARY_SELF_INTERSECTS -> AlignNotice.BOUNDARY_CROSS
            Rejection.BOUNDARY_TOO_LARGE -> AlignNotice.BOUNDARY_LARGE
            else -> AlignNotice.BOUNDARY_SMALL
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
     * with the markers. Otherwise the markers land where they are in the current plan frame, and Change markers never
     * rebases. Either way FR-07 replaces the anchors.
     */
    private fun finishNewMarkers(state: AlignState, plan: Plan): AlignResult {
        val a = state.a
        val b = state.b
        val labelA = state.labelA
        val labelB = state.labelB
        val transform = state.transform
        if (a == null || b == null || labelA == null || labelB == null || transform == null) return AlignResult(state)
        val done = cleared(state).copy(step = AlignStep.Aligned, fromAligned = false)
        val anchors = AnchorRequest.ReplaceBoth(anchorIds(plan))
        if (!plan.isEmpty || state.fromAligned) {
            val action = PlanAction.SetMarkers(AlignMath.toPlan(transform, a), labelA, AlignMath.toPlan(transform, b), labelB)
            return AlignResult(done, listOf(stepEvt(AlignStep.Aligned)), listOf(action), anchors = anchors)
        }
        val psi = Angles.normalize(Math.toDegrees(atan2(b.z - a.z, b.x - a.x)))
        val rebased = TwoPointFit(AlignTransform(psi, a.x, a.z, state.groundY), 0.0)
        val action = PlanAction.SetMarkers(Vec2.ZERO, labelA, Vec2(a.distanceTo(b), 0.0), labelB)
        return AlignResult(
            done.copy(transform = rebased.transform, source = AlignSource.START, residualM = 0.0),
            listOf(doneEvt(AlignSource.START, rebased), stepEvt(AlignStep.Aligned)),
            listOf(action),
            anchors = anchors,
        )
    }

    private fun back(state: AlignState): AlignResult =
        when (val step = state.step) {
            is AlignStep.PinchA -> if (state.fromAligned) cancel(state) else toStep(state.copy(a = null), AlignStep.GroundCheck)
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
                groundY = fit.transform.groundY,
                a = null,
                b = null,
                pendingFit = null,
                sideEdge = null,
                stale = false,
                fromAligned = false,
                rebaseReason = null,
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
            AlignStep.LoadingAnchors -> Evt("align_step", "step" to "LOADING_ANCHORS", "purpose" to null)
            AlignStep.GroundCheck -> Evt("align_step", "step" to "GROUND_CHECK", "purpose" to null)
            is AlignStep.PinchA -> Evt("align_step", "step" to "PINCH_A", "purpose" to step.purpose)
            is AlignStep.PinchB -> Evt("align_step", "step" to "PINCH_B", "purpose" to step.purpose)
            is AlignStep.Labels -> Evt("align_step", "step" to "LABELS", "purpose" to step.marker)
            AlignStep.SideOffer -> Evt("align_step", "step" to "SIDE_OFFER", "purpose" to null)
            AlignStep.Aligned -> Evt("align_step", "step" to "ALIGNED", "purpose" to null)
        }

    private const val REASON_NONE = "none"
    private const val DEBUG_LABEL_A = "Debug A"
    private const val DEBUG_LABEL_B = "Debug B"
    private const val DEBUG_SEPARATION_M = 5.0
    private const val AXIS_EPS = 1e-6
    private const val MARKER_ON_CORNER_M = 0.005
}
