package com.uaybalam.gaia.core.editor

import com.uaybalam.gaia.core.catalog.Catalog
import com.uaybalam.gaia.core.config.BoundaryWalkConfig
import com.uaybalam.gaia.core.config.EditorConfig
import com.uaybalam.gaia.core.config.GardenConfig
import com.uaybalam.gaia.core.config.PlotConfig
import com.uaybalam.gaia.core.garden.PlaceMath
import com.uaybalam.gaia.core.garden.UserPose
import com.uaybalam.gaia.core.geom.Angles
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.log.Evt
import com.uaybalam.gaia.core.plan.MoveHow
import com.uaybalam.gaia.core.plan.PinKind
import com.uaybalam.gaia.core.plan.PlaceSource
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.plan.PlanAction
import kotlin.math.abs

/** What the editor needs to know about the world. */
class EditContext(
    val plan: Plan,
    val catalog: Catalog,
    val snap: SnapSettings,
    /** False in the garden until the plan is ALIGNED with both markers (FR-04); true with the Stage closed. */
    val canEdit: Boolean,
    /** Where the user stands, in plan meters; null without a fresh head pose (FR-30). */
    val user: UserPose?,
    /** The site frame's turn (FR-42), 0 without a boundary. */
    val psi0Deg: Double = 0.0,
    /** False while the alignment is stale: a walk keeps its corners and takes no more (FR-17). */
    val fresh: Boolean = true,
    /** For Cancel's two taps while walking (FR-04). */
    val nowMs: Long = 0L,
    /** What a new pin is called until it's renamed, in the app's language (FR-23). */
    val pinLabel: (PinKind) -> String = PinKind::defaultLabel,
)

/** Why the deselection happened (`item_deselected reason`). */
enum class DeselectReason(val evt: String) {
    GROUND("ground"),
    CANCEL("cancel"),
    DELETED("deleted"),
    MODE("mode"),
}

/** User intents the editor understands (FR-04, FR-09–FR-11, FR-16–FR-23, SP-06). Positions are plan meters. */
sealed interface EditorIntent {
    data class Arm(val typeId: String) : EditorIntent

    data class SetKeepPlacing(val on: Boolean) : EditorIntent

    data object Cancel : EditorIntent

    data class GroundTap(val p: Vec2) : EditorIntent

    /**
     * FR-40: a pinch on the 3D preview's soil or lawn, or a tap on the 2D map: places the armed item there facing the site
     * frame (`source=map`), moves the moving one there, or deselects.
     */
    data class MapTap(val p: Vec2) : EditorIntent

    /** FR-40's "+": places [typeId] at [p], already chosen and snapped, facing the site frame. */
    data class PlaceAt(val typeId: String, val p: Vec2, val source: PlaceSource) : EditorIntent

    /** A pinch on an item. [hit] is the point under the pinch, when the SDK reported one. */
    data class ItemTap(val uid: String, val hit: Vec2?) : EditorIntent

    data class CornerTap(val index: Int) : EditorIntent

    data class PostTap(val edge: Int) : EditorIntent

    data class PinTap(val uid: String) : EditorIntent

    data class MarkerTap(val at: Vec2) : EditorIntent

    data class Select(val uid: String) : EditorIntent

    data class SelectPin(val uid: String) : EditorIntent

    data class SelectEdge(val edge: Int) : EditorIntent

    data class Deselect(val reason: DeselectReason) : EditorIntent

    data object PlaceHere : EditorIntent

    data class Placed(val uid: String) : EditorIntent

    data object BeginMove : EditorIntent

    data object BringHere : EditorIntent

    /** [headingDeg] is the direction ↑ means on the plan: the user's heading in the garden, the view's forward indoors (FR-40). */
    data class NudgeBy(val dir: NudgeDir, val headingDeg: Double? = null) : EditorIntent

    data class Rotate(val deltaDeg: Double) : EditorIntent

    data class Raise(val up: Boolean) : EditorIntent

    data object SquareEdge : EditorIntent

    data object Duplicate : EditorIntent

    data object Delete : EditorIntent

    data class DragStart(val uid: String) : EditorIntent

    data class DragBy(val dx: Double, val dz: Double) : EditorIntent

    data object DragEnd : EditorIntent

    /** Both hands took hold of an item to twist it (2026-11-25). */
    data class TwistStart(val uid: String) : EditorIntent

    /** The twist turned this much more, in degrees of yaw. */
    data class TwistBy(val deltaDeg: Double) : EditorIntent

    /** Both hands let go: one undo step. */
    data object TwistEnd : EditorIntent

    data object BeginWalk : EditorIntent

    data object CornerAtFeet : EditorIntent

    data object UndoCorner : EditorIntent

    data object FinishWalk : EditorIntent

    /** The walked boundary was accepted. */
    data object WalkFinished : EditorIntent

    /** Ends a walk without Cancel's second tap: leaving the garden, or DBG `walk_cancel`. */
    data object DiscardWalk : EditorIntent

    data object BeginMoveCorner : EditorIntent

    data object DeleteCorner : EditorIntent

    /** Corners were added or removed, so numbered selections no longer mean what they did. */
    data object CornersRenumbered : EditorIntent

    data class SetEdgeLength(val edge: Int, val length: Double) : EditorIntent

    data class FenceEdge(val edge: Int) : EditorIntent

    data object BeginMeasure : EditorIntent

    data object MeasureFromFeet : EditorIntent

    data object ClearMeasures : EditorIntent

    data class ChoosePin(val kind: PinKind) : EditorIntent

    data class RenamePin(val uid: String, val label: String) : EditorIntent

    data class DeletePin(val uid: String) : EditorIntent

    /** Leaving the Measure, Pins or Boundary tool ends what it started, except a walk. */
    data object EndTool : EditorIntent
}

/** A notice the editor asks for (UI-22). */
enum class EditorNotice { TOO_FAR, WALK_CLOSER, TOO_MANY_CORNERS }

/** The editor's answer: its new state, at most one plan action to apply, and what to log and show. */
class EditorResult(
    val state: EditorState,
    val action: PlanAction? = null,
    val events: List<Evt> = emptyList(),
    val notice: EditorNotice? = null,
)

/** The editor's rules (FR-04, SP-06). Pure: `SessionCoordinator` applies the plan actions it returns. */
object EditorReducer {
    fun reduce(state: EditorState, intent: EditorIntent, ctx: EditContext): EditorResult {
        if (needsAlignment(intent) && !ctx.canEdit) {
            return EditorResult(state, events = listOf(Evt("intent_ignored", "reason" to "not_aligned")))
        }
        return when (intent) {
            is EditorIntent.Arm -> arm(state, intent)
            is EditorIntent.SetKeepPlacing -> EditorResult(state.copy(keepPlacing = intent.on))
            EditorIntent.Cancel -> cancel(state, ctx)
            is EditorIntent.GroundTap -> groundTap(state, intent.p, ctx)
            is EditorIntent.MapTap -> mapTap(state, intent.p, ctx)
            is EditorIntent.PlaceAt -> EditorResult(state, PlanAction.PlaceItem(intent.typeId, intent.p.x, intent.p.z, siteFacing(ctx), intent.source))
            is EditorIntent.ItemTap -> itemTap(state, intent, ctx)
            is EditorIntent.CornerTap -> cornerTap(state, intent.index, ctx)
            is EditorIntent.PostTap -> postTap(state, intent.edge)
            is EditorIntent.PinTap -> pinTap(state, intent.uid, ctx)
            is EditorIntent.MarkerTap -> markerTap(state, intent.at, ctx)
            is EditorIntent.Select -> select(state, intent.uid, ctx)
            is EditorIntent.SelectPin -> selectPin(state, intent.uid, ctx)
            is EditorIntent.SelectEdge -> selectEdge(state, intent.edge, ctx)
            is EditorIntent.Deselect -> deselect(state, intent.reason)
            EditorIntent.PlaceHere -> placeHere(state, ctx)
            is EditorIntent.Placed -> placed(state, intent.uid, ctx)
            EditorIntent.BeginMove -> beginMove(state)
            EditorIntent.BringHere -> bringHere(state, ctx)
            is EditorIntent.NudgeBy -> nudge(state, intent.dir, intent.headingDeg, ctx)
            is EditorIntent.Rotate -> onSelected(state) { PlanAction.RotateItem(it, intent.deltaDeg) }
            is EditorIntent.Raise ->
                onSelected(state) {
                    PlanAction.RaiseItem(it, if (intent.up) GardenConfig.DY_STEP_M else -GardenConfig.DY_STEP_M)
                }
            EditorIntent.SquareEdge -> squareEdge(state, ctx)
            EditorIntent.Duplicate -> onSelected(state) { PlanAction.DuplicateItem(it, ctx.snap) }
            EditorIntent.Delete -> onSelected(state) { PlanAction.DeleteItem(it) }
            is EditorIntent.DragStart -> dragStart(state, intent.uid, ctx)
            is EditorIntent.DragBy -> dragBy(state, intent)
            EditorIntent.DragEnd -> dragEnd(state, ctx)
            is EditorIntent.TwistStart -> twistStart(state, intent.uid, ctx)
            is EditorIntent.TwistBy -> twistBy(state, intent)
            EditorIntent.TwistEnd -> twistEnd(state, ctx)
            EditorIntent.BeginWalk -> beginWalk(state)
            EditorIntent.CornerAtFeet -> cornerAtFeet(state, ctx)
            EditorIntent.UndoCorner -> undoCorner(state)
            EditorIntent.FinishWalk -> finishWalk(state)
            EditorIntent.WalkFinished -> if (state.mode is EditorMode.Walking) toIdle(state, emptyList()) else EditorResult(state)
            EditorIntent.DiscardWalk -> discardWalk(state)
            EditorIntent.BeginMoveCorner -> beginMoveCorner(state)
            EditorIntent.DeleteCorner -> state.selectedCorner?.let { EditorResult(state, PlanAction.DeleteVertex(it)) } ?: EditorResult(state)
            EditorIntent.CornersRenumbered -> cornersRenumbered(state)
            is EditorIntent.SetEdgeLength -> EditorResult(state, PlanAction.SetEdgeLength(intent.edge, intent.length))
            is EditorIntent.FenceEdge -> EditorResult(state, PlanAction.PlaceFenceEdge(intent.edge))
            EditorIntent.BeginMeasure -> beginMeasure(state)
            EditorIntent.MeasureFromFeet -> measureFromFeet(state, ctx)
            EditorIntent.ClearMeasures -> EditorResult(state, PlanAction.ClearMeasurements)
            is EditorIntent.ChoosePin -> choosePin(state, intent.kind)
            is EditorIntent.RenamePin -> EditorResult(state, PlanAction.RenamePin(intent.uid, intent.label))
            is EditorIntent.DeletePin -> deletePin(state, intent.uid)
            EditorIntent.EndTool -> endTool(state)
        }
    }

    /** Everything that edits waits for the alignment; a selection from a list, Cancel and a walk's own ending don't. */
    private fun needsAlignment(intent: EditorIntent): Boolean =
        when (intent) {
            EditorIntent.Cancel,
            is EditorIntent.SetKeepPlacing,
            is EditorIntent.Select,
            is EditorIntent.SelectPin,
            is EditorIntent.SelectEdge,
            is EditorIntent.Deselect,
            is EditorIntent.Placed,
            is EditorIntent.DragBy,
            EditorIntent.DragEnd,
            is EditorIntent.TwistBy,
            EditorIntent.TwistEnd,
            EditorIntent.UndoCorner,
            EditorIntent.WalkFinished,
            EditorIntent.DiscardWalk,
            EditorIntent.CornersRenumbered,
            EditorIntent.EndTool,
            -> false
            else -> true
        }

    /** A walk isn't ended by arming (FR-04), and the rail doesn't offer it while walking. */
    private fun arm(state: EditorState, intent: EditorIntent.Arm): EditorResult {
        if (state.mode is EditorMode.Walking) return ignored(state, REASON_WALKING)
        if (state.mode == EditorMode.Armed(intent.typeId)) {
            return toIdle(state, listOf(Evt("item_disarmed", "reason" to "toggle")))
        }
        val events = ArrayList<Evt>()
        if (state.mode is EditorMode.Armed) events += Evt("item_disarmed", "reason" to "mode")
        state.selectedUid?.let { events += Evt("item_deselected", "reason" to DeselectReason.MODE.evt) }
        val next = EditorMode.Armed(intent.typeId)
        events += Evt("item_armed", "type" to intent.typeId, "keep" to state.keepPlacing)
        events += modeChanged(state.mode, next)
        return EditorResult(state.withoutSelection().copy(mode = next), events = events)
    }

    private fun cancel(state: EditorState, ctx: EditContext): EditorResult =
        when (val mode = state.mode) {
            EditorMode.Idle -> deselect(state, DeselectReason.CANCEL)
            is EditorMode.Armed -> toIdle(state, listOf(Evt("item_disarmed", "reason" to "cancel")))
            is EditorMode.Walking -> cancelWalk(state, mode, ctx)
            is EditorMode.Moving,
            is EditorMode.Dragging,
            is EditorMode.Twisting,
            is EditorMode.Measuring,
            is EditorMode.Pinning,
            is EditorMode.MovingCorner,
            -> toIdle(state, emptyList())
        }

    /** With two or more corners it takes a second tap within `CONFIRM_ARM_MS`, because the corners are real walking (FR-17). */
    private fun cancelWalk(state: EditorState, mode: EditorMode.Walking, ctx: EditContext): EditorResult {
        val armedAt = mode.cancelArmedAtMs
        val confirmed = armedAt != null && ctx.nowMs - armedAt <= EditorConfig.CONFIRM_ARM_MS
        if (mode.points.size >= MIN_POINTS_TO_CONFIRM && !confirmed) {
            return EditorResult(state.copy(mode = mode.copy(cancelArmedAtMs = ctx.nowMs)))
        }
        return discardWalk(state)
    }

    private fun groundTap(state: EditorState, p: Vec2, ctx: EditContext): EditorResult =
        when (val mode = state.mode) {
            EditorMode.Idle -> deselect(state, DeselectReason.GROUND)
            is EditorMode.Armed -> placeAt(state, mode.typeId, p, ctx)
            is EditorMode.Moving -> moveTo(state, mode.uid, p, ctx)
            is EditorMode.Dragging, is EditorMode.Twisting -> EditorResult(state)
            is EditorMode.Walking -> walkCorner(state, mode, p, HOW_PINCH, ctx)
            is EditorMode.Measuring -> measurePoint(state, mode, p, ctx)
            is EditorMode.Pinning -> addPin(state, mode.kind, p, ctx)
            is EditorMode.MovingCorner -> moveCorner(state, mode.index, p, ctx)
        }

    private fun mapTap(state: EditorState, p: Vec2, ctx: EditContext): EditorResult =
        when (val mode = state.mode) {
            EditorMode.Idle -> deselect(state, DeselectReason.GROUND)
            is EditorMode.Armed -> {
                val at = Snap.point(p, ctx.snap, ctx.psi0Deg)
                EditorResult(state, PlanAction.PlaceItem(mode.typeId, at.x, at.z, siteFacing(ctx), PlaceSource.MAP))
            }
            is EditorMode.Moving -> {
                val at = Snap.point(p, ctx.snap, ctx.psi0Deg)
                val idle = toIdle(state, emptyList())
                EditorResult(idle.state, PlanAction.MoveItem(mode.uid, at.x, at.z, MoveHow.MAP), idle.events)
            }
            else -> EditorResult(state)
        }

    /** Indoors an item is placed square to the site frame: yaw ψ0 on the plan (FR-40, FR-42). */
    private fun siteFacing(ctx: EditContext): Double = Angles.normalize(ctx.psi0Deg)

    private fun itemTap(state: EditorState, intent: EditorIntent.ItemTap, ctx: EditContext): EditorResult {
        val hit = intent.hit ?: ctx.plan.item(intent.uid)?.position
        return when (state.mode) {
            EditorMode.Idle -> select(state, intent.uid, ctx)
            is EditorMode.Dragging, is EditorMode.Twisting -> EditorResult(state)
            // SP-06: in every other mode, a pinch on an item means the ground under it (plants into beds).
            else -> if (hit == null) EditorResult(state) else groundTap(state, hit, ctx)
        }
    }

    /** SP-06: a flag selects its corner, gives a tape its end, or takes over a corner move. */
    private fun cornerTap(state: EditorState, index: Int, ctx: EditContext): EditorResult {
        val corner = ctx.plan.plot.vertices.getOrNull(index) ?: return EditorResult(state)
        return when (val mode = state.mode) {
            EditorMode.Idle -> EditorResult(state.withoutSelection().copy(selectedCorner = index), events = listOf(cornerSelected(index)))
            is EditorMode.Measuring -> measurePoint(state, mode, corner, ctx)
            is EditorMode.MovingCorner ->
                EditorResult(
                    state.withoutSelection().copy(mode = EditorMode.MovingCorner(index), selectedCorner = index),
                    events = listOf(cornerSelected(index)),
                )
            else -> EditorResult(state)
        }
    }

    private fun postTap(state: EditorState, edge: Int): EditorResult =
        if (state.mode == EditorMode.Idle) EditorResult(state, PlanAction.InsertVertex(edge)) else EditorResult(state)

    private fun pinTap(state: EditorState, uid: String, ctx: EditContext): EditorResult {
        val pin = ctx.plan.pins.firstOrNull { it.uid == uid } ?: return EditorResult(state)
        return when (val mode = state.mode) {
            EditorMode.Idle -> selectPin(state, uid, ctx)
            is EditorMode.Measuring -> measurePoint(state, mode, pin.position, ctx)
            else -> EditorResult(state)
        }
    }

    private fun markerTap(state: EditorState, at: Vec2, ctx: EditContext): EditorResult {
        val mode = state.mode as? EditorMode.Measuring ?: return EditorResult(state)
        return measurePoint(state, mode, at, ctx)
    }

    private fun placeAt(state: EditorState, typeId: String, at: Vec2, ctx: EditContext): EditorResult {
        val user = ctx.user
        val distance = user?.position?.distanceTo(at)
        if (distance != null && distance > GardenConfig.PLACE_MAX_DIST_M) {
            val blocked = Evt("placement_blocked", "type" to typeId, "reason" to "too_far")
            return EditorResult(state, events = listOf(blocked), notice = EditorNotice.TOO_FAR)
        }
        val p = Snap.point(at, ctx.snap, ctx.psi0Deg)
        val yaw = if (user == null) 0.0 else PlaceMath.faceUser(p, user, ctx.psi0Deg)
        val userDistance = user?.position?.distanceTo(p)
        return EditorResult(state, PlanAction.PlaceItem(typeId, p.x, p.z, yaw, PlaceSource.PINCH, userDistance))
    }

    private fun placeHere(state: EditorState, ctx: EditContext): EditorResult {
        val mode = state.mode as? EditorMode.Armed ?: return EditorResult(state)
        val user = ctx.user ?: return EditorResult(state)
        val type = ctx.catalog[mode.typeId] ?: return EditorResult(state)
        val spot = PlaceMath.placeHere(user, type.footprintW, type.footprintD, ctx.snap, ctx.psi0Deg)
        return EditorResult(state, PlanAction.PlaceItem(mode.typeId, spot.x, spot.z, spot.yawDeg, PlaceSource.HERE))
    }

    /** A placement went through: with Keep placing stay armed; otherwise select the new item. */
    private fun placed(state: EditorState, uid: String, ctx: EditContext): EditorResult {
        if (state.mode !is EditorMode.Armed) return select(state, uid, ctx)
        if (state.keepPlacing) return EditorResult(state)
        val type = ctx.plan.item(uid)?.typeId
        val events =
            listOf(
                Evt("item_disarmed", "reason" to "placed"),
                modeChanged(state.mode, EditorMode.Idle),
                Evt("item_selected", "uid" to uid, "type" to type),
            )
        return EditorResult(state.withoutSelection().copy(mode = EditorMode.Idle, selectedUid = uid), events = events)
    }

    private fun moveTo(state: EditorState, uid: String, at: Vec2, ctx: EditContext): EditorResult {
        val distance = ctx.user?.position?.distanceTo(at)
        if (distance != null && distance > GardenConfig.PLACE_MAX_DIST_M) {
            return EditorResult(state, notice = EditorNotice.TOO_FAR)
        }
        val p = Snap.point(at, ctx.snap, ctx.psi0Deg)
        val idle = toIdle(state, emptyList())
        return EditorResult(idle.state, PlanAction.MoveItem(uid, p.x, p.z, MoveHow.TAP), idle.events)
    }

    private fun select(state: EditorState, uid: String, ctx: EditContext): EditorResult {
        val item = ctx.plan.item(uid) ?: return EditorResult(state)
        if (state.selectedUid == uid && state.mode == EditorMode.Idle) return EditorResult(state)
        val events = ArrayList<Evt>()
        if (state.mode != EditorMode.Idle) events += modeChanged(state.mode, EditorMode.Idle)
        events += Evt("item_selected", "uid" to uid, "type" to item.typeId)
        return EditorResult(state.withoutSelection().copy(mode = EditorMode.Idle, selectedUid = uid), events = events)
    }

    /** The Pins tool stays open after adding or picking a pin. */
    private fun selectPin(state: EditorState, uid: String, ctx: EditContext): EditorResult {
        if (ctx.plan.pins.none { it.uid == uid }) return EditorResult(state)
        val selected = Evt("pin_selected", "uid" to uid)
        if (state.mode is EditorMode.Pinning || state.mode == EditorMode.Idle) {
            return EditorResult(state.withoutSelection().copy(selectedPinUid = uid), events = listOf(selected))
        }
        val next = state.withoutSelection().copy(mode = EditorMode.Idle, selectedPinUid = uid)
        return EditorResult(next, events = listOf(modeChanged(state.mode, EditorMode.Idle), selected))
    }

    private fun selectEdge(state: EditorState, edge: Int, ctx: EditContext): EditorResult {
        if (edge !in ctx.plan.plot.vertices.indices) return EditorResult(state)
        return EditorResult(state.withoutSelection().copy(selectedEdge = edge))
    }

    private fun deselect(state: EditorState, reason: DeselectReason): EditorResult {
        if (!state.hasSelection) return EditorResult(state)
        val events = if (state.selectedUid != null) listOf(Evt("item_deselected", "reason" to reason.evt)) else emptyList()
        return EditorResult(state.withoutSelection(), events = events)
    }

    private fun beginMove(state: EditorState): EditorResult {
        val uid = state.selectedUid ?: return EditorResult(state)
        val next = EditorMode.Moving(uid)
        return EditorResult(state.copy(mode = next), events = listOf(modeChanged(state.mode, next)))
    }

    private fun bringHere(state: EditorState, ctx: EditContext): EditorResult {
        val uid = state.selectedUid ?: return EditorResult(state)
        val user = ctx.user ?: return EditorResult(state)
        val item = ctx.plan.item(uid) ?: return EditorResult(state)
        val type = ctx.catalog[item.typeId] ?: return EditorResult(state)
        val p = PlaceMath.bringHere(user, type.footprintW, type.footprintD, item.yawDeg, ctx.snap, ctx.psi0Deg)
        return EditorResult(state, PlanAction.MoveItem(uid, p.x, p.z, MoveHow.HERE))
    }

    private fun nudge(state: EditorState, dir: NudgeDir, viewHeading: Double?, ctx: EditContext): EditorResult {
        val uid = state.selectedUid ?: return EditorResult(state)
        val item = ctx.plan.item(uid) ?: return EditorResult(state)
        val heading = viewHeading ?: ctx.user?.headingDeg ?: NO_POSE_HEADING
        val p = Nudge.target(item.position, dir, heading, ctx.snap, ctx.psi0Deg)
        return EditorResult(state, PlanAction.MoveItem(uid, p.x, p.z, MoveHow.NUDGE))
    }

    private fun onSelected(state: EditorState, action: (String) -> PlanAction): EditorResult {
        val uid = state.selectedUid ?: return EditorResult(state)
        return EditorResult(state, action(uid))
    }

    /** FR-11: without a boundary there's nothing to square to. */
    private fun squareEdge(state: EditorState, ctx: EditContext): EditorResult {
        val item = state.selectedUid?.let(ctx.plan::item) ?: return EditorResult(state)
        val yaw = SquareToEdge.yaw(item.position, item.yawDeg, ctx.plan.plot.vertices) ?: return EditorResult(state)
        return EditorResult(state, PlanAction.SetItemYaw(item.uid, yaw))
    }

    /** SP-06: an item drag works in IDLE and MOVING, and nothing else starts one. */
    private fun dragStart(state: EditorState, uid: String, ctx: EditContext): EditorResult {
        if (state.mode !is EditorMode.Idle && state.mode !is EditorMode.Moving) return EditorResult(state)
        val item = ctx.plan.item(uid) ?: return EditorResult(state)
        val next = EditorMode.Dragging(uid, item.x, item.z)
        val events = ArrayList<Evt>()
        events += modeChanged(state.mode, next)
        if (state.selectedUid != uid) events += Evt("item_selected", "uid" to uid, "type" to item.typeId)
        return EditorResult(state.withoutSelection().copy(mode = next, selectedUid = uid), events = events)
    }

    private fun dragBy(state: EditorState, intent: EditorIntent.DragBy): EditorResult {
        val mode = state.mode as? EditorMode.Dragging ?: return EditorResult(state)
        return EditorResult(state.copy(mode = mode.copy(dx = mode.dx + intent.dx, dz = mode.dz + intent.dz)))
    }

    /** One undo step on release. A total under [GardenConfig.DRAG_MIN_M] was only a tap, which selected the item. */
    private fun dragEnd(state: EditorState, ctx: EditContext): EditorResult {
        val mode = state.mode as? EditorMode.Dragging ?: return EditorResult(state)
        val idle = toIdle(state, emptyList())
        if (Vec2(mode.dx, mode.dz).length() < GardenConfig.DRAG_MIN_M) return idle
        val p = mode.candidate(ctx.snap, ctx.psi0Deg)
        return EditorResult(idle.state, PlanAction.MoveItem(mode.uid, p.x, p.z, MoveHow.DRAG), idle.events)
    }

    /** A twist works where a drag does: in IDLE and MOVING (the session ends a running drag first). */
    private fun twistStart(state: EditorState, uid: String, ctx: EditContext): EditorResult {
        if (state.mode !is EditorMode.Idle && state.mode !is EditorMode.Moving) return EditorResult(state)
        val item = ctx.plan.item(uid) ?: return EditorResult(state)
        val next = EditorMode.Twisting(uid, item.yawDeg)
        val events = ArrayList<Evt>()
        events += modeChanged(state.mode, next)
        if (state.selectedUid != uid) events += Evt("item_selected", "uid" to uid, "type" to item.typeId)
        return EditorResult(state.withoutSelection().copy(mode = next, selectedUid = uid), events = events)
    }

    private fun twistBy(state: EditorState, intent: EditorIntent.TwistBy): EditorResult {
        val mode = state.mode as? EditorMode.Twisting ?: return EditorResult(state)
        return EditorResult(state.copy(mode = mode.copy(deltaDeg = mode.deltaDeg + intent.deltaDeg)))
    }

    /** One undo step on release. A total under [GardenConfig.TWIST_MIN_DEG] was only a grab. */
    private fun twistEnd(state: EditorState, ctx: EditContext): EditorResult {
        val mode = state.mode as? EditorMode.Twisting ?: return EditorResult(state)
        val idle = toIdle(state, emptyList())
        if (abs(mode.deltaDeg) < GardenConfig.TWIST_MIN_DEG) return idle
        val yaw = mode.candidate(ctx.snap.on, ctx.psi0Deg)
        if (Angles.between(yaw, mode.startYawDeg) < YAW_EPS_DEG) return idle
        return EditorResult(idle.state, PlanAction.SetItemYaw(mode.uid, yaw), idle.events + Evt("item_twisted", "uid" to mode.uid, "deg" to Angles.shortest(mode.startYawDeg, yaw)))
    }

    private fun beginWalk(state: EditorState): EditorResult {
        if (state.mode is EditorMode.Walking) return EditorResult(state)
        val next = EditorMode.Walking()
        val events = ArrayList<Evt>()
        state.selectedUid?.let { events += Evt("item_deselected", "reason" to DeselectReason.MODE.evt) }
        if (state.mode is EditorMode.Armed) events += Evt("item_disarmed", "reason" to "mode")
        events += Evt("boundary_walk_started")
        events += modeChanged(state.mode, next)
        return EditorResult(state.withoutSelection().copy(mode = next), events = events)
    }

    private fun cornerAtFeet(state: EditorState, ctx: EditContext): EditorResult {
        val mode = state.mode as? EditorMode.Walking ?: return EditorResult(state)
        val user = ctx.user ?: return EditorResult(state)
        return walkCorner(state, mode, user.position, HOW_FEET, ctx)
    }

    private fun walkCorner(state: EditorState, mode: EditorMode.Walking, at: Vec2, how: String, ctx: EditContext): EditorResult {
        if (!ctx.fresh) return cornerIgnored(state, REASON_STALE)
        if (how == HOW_PINCH) {
            val distance = ctx.user?.position?.distanceTo(at)
            if (distance != null && distance > BoundaryWalkConfig.PINCH_MAX_M) {
                return EditorResult(state, events = listOf(cornerIgnoredEvt(REASON_TOO_FAR)), notice = EditorNotice.WALK_CLOSER)
            }
        }
        return when (val step = BoundaryWalk.add(mode.points, at)) {
            is WalkStep.Added -> {
                val points = mode.points + step.corner
                val event =
                    Evt(
                        "boundary_corner_added",
                        "n" to points.size,
                        "x" to step.corner.x,
                        "z" to step.corner.z,
                        "how" to how,
                        "edge" to if (points.size >= 2) points.size - 2 else null,
                    )
                EditorResult(state.copy(mode = EditorMode.Walking(points)), events = listOf(event))
            }
            is WalkStep.Ignored ->
                EditorResult(
                    state,
                    events = listOf(cornerIgnoredEvt(step.reason)),
                    notice = if (step.reason == BoundaryWalk.TOO_MANY) EditorNotice.TOO_MANY_CORNERS else null,
                )
            WalkStep.Closes -> finishWalk(state)
        }
    }

    private fun cornerIgnored(state: EditorState, reason: String) = EditorResult(state, events = listOf(cornerIgnoredEvt(reason)))

    private fun cornerIgnoredEvt(reason: String) = Evt("boundary_corner_ignored", "reason" to reason)

    private fun undoCorner(state: EditorState): EditorResult {
        val mode = state.mode as? EditorMode.Walking ?: return EditorResult(state)
        if (mode.points.isEmpty()) return EditorResult(state)
        val event = Evt("boundary_corner_undone", "n" to mode.points.size)
        return EditorResult(state.copy(mode = EditorMode.Walking(mode.points.dropLast(1))), events = listOf(event))
    }

    /** The reducer checks it (FR-15); the walk ends only when that's accepted, so a refused one keeps its corners. */
    private fun finishWalk(state: EditorState): EditorResult {
        val mode = state.mode as? EditorMode.Walking ?: return EditorResult(state)
        return EditorResult(state, PlanAction.SetBoundary(mode.points))
    }

    private fun discardWalk(state: EditorState): EditorResult {
        if (state.mode !is EditorMode.Walking) return EditorResult(state)
        return toIdle(state, listOf(Evt("boundary_walk_cancelled")))
    }

    private fun beginMoveCorner(state: EditorState): EditorResult {
        val corner = state.selectedCorner ?: return EditorResult(state)
        val next = EditorMode.MovingCorner(corner)
        return EditorResult(state.copy(mode = next), events = listOf(modeChanged(state.mode, next)))
    }

    /** Site-defining pinches stay within reach (D-11). One undo step, in the garden's 0.01 m (FR-16). */
    private fun moveCorner(state: EditorState, index: Int, at: Vec2, ctx: EditContext): EditorResult {
        val distance = ctx.user?.position?.distanceTo(at)
        if (distance != null && distance > BoundaryWalkConfig.PINCH_MAX_M) {
            return EditorResult(state, notice = EditorNotice.WALK_CLOSER)
        }
        val idle = toIdle(state, emptyList())
        return EditorResult(idle.state, PlanAction.MoveVertex(index, at.x, at.z, PlotConfig.GARDEN_SNAP_M), idle.events)
    }

    private fun cornersRenumbered(state: EditorState): EditorResult {
        val next = state.copy(selectedCorner = null, selectedEdge = null)
        if (state.mode !is EditorMode.MovingCorner) return EditorResult(next)
        return EditorResult(next.copy(mode = EditorMode.Idle), events = listOf(modeChanged(state.mode, EditorMode.Idle)))
    }

    private fun beginMeasure(state: EditorState): EditorResult {
        if (state.mode is EditorMode.Measuring || state.mode is EditorMode.Walking) return EditorResult(state)
        val next = EditorMode.Measuring()
        val events = ArrayList<Evt>()
        state.selectedUid?.let { events += Evt("item_deselected", "reason" to DeselectReason.MODE.evt) }
        if (state.mode is EditorMode.Armed) events += Evt("item_disarmed", "reason" to "mode")
        events += modeChanged(state.mode, next)
        return EditorResult(state.withoutSelection().copy(mode = next), events = events)
    }

    private fun measureFromFeet(state: EditorState, ctx: EditContext): EditorResult {
        val mode = state.mode as? EditorMode.Measuring ?: return EditorResult(state)
        val user = ctx.user ?: return EditorResult(state)
        return measurePoint(state, mode, user.position, ctx)
    }

    /** The first point sets A, and the second adds the tape (one undo step, FR-21). The same spot twice isn't a tape. */
    private fun measurePoint(state: EditorState, mode: EditorMode.Measuring, at: Vec2, ctx: EditContext): EditorResult {
        val p = Measure.point(at, ctx.plan)
        val a = mode.pendingA ?: return EditorResult(state.copy(mode = mode.copy(pendingA = p)))
        if (a == p) return ignored(state, REASON_SAME_POINT)
        return EditorResult(state.copy(mode = mode.copy(pendingA = null)), PlanAction.AddMeasurement(a, p))
    }

    /** A kind is what arms the Pins tool (FR-23), and it stays armed for the next pin. */
    private fun choosePin(state: EditorState, kind: PinKind): EditorResult {
        if (state.mode is EditorMode.Walking) return ignored(state, REASON_WALKING)
        val next = EditorMode.Pinning(kind)
        if (state.mode == next) return EditorResult(state)
        val events = ArrayList<Evt>()
        state.selectedUid?.let { events += Evt("item_deselected", "reason" to DeselectReason.MODE.evt) }
        if (state.mode is EditorMode.Armed) events += Evt("item_disarmed", "reason" to "mode")
        events += modeChanged(state.mode, next)
        return EditorResult(state.withoutSelection().copy(mode = next), events = events)
    }

    private fun addPin(state: EditorState, kind: PinKind, at: Vec2, ctx: EditContext): EditorResult =
        EditorResult(state, PlanAction.AddPin(kind, ctx.pinLabel(kind), at.x, at.z))

    private fun deletePin(state: EditorState, uid: String): EditorResult {
        val next = if (state.selectedPinUid == uid) state.copy(selectedPinUid = null) else state
        return EditorResult(next, PlanAction.DeletePin(uid))
    }

    private fun endTool(state: EditorState): EditorResult =
        when (state.mode) {
            is EditorMode.Measuring, is EditorMode.Pinning, is EditorMode.MovingCorner -> toIdle(state, emptyList())
            is EditorMode.Armed -> toIdle(state, listOf(Evt("item_disarmed", "reason" to "mode")))
            else -> EditorResult(state)
        }

    private fun ignored(state: EditorState, reason: String) =
        EditorResult(state, events = listOf(Evt("intent_ignored", "reason" to reason)))

    private fun cornerSelected(index: Int) = Evt("corner_selected", "i" to index)

    private fun toIdle(state: EditorState, events: List<Evt>): EditorResult =
        EditorResult(state.copy(mode = EditorMode.Idle), events = events + modeChanged(state.mode, EditorMode.Idle))

    private fun modeChanged(from: EditorMode, to: EditorMode) = Evt("mode_changed", "from" to from.name, "to" to to.name)

    /** Without a head pose, "forward" is the Stage's forward at open (FR-30). */
    private const val NO_POSE_HEADING = 270.0
    private const val MIN_POINTS_TO_CONFIRM = 2
    private const val YAW_EPS_DEG = 1e-6
    private const val HOW_PINCH = "pinch"
    private const val HOW_FEET = "feet"
    private const val REASON_STALE = "stale"
    private const val REASON_TOO_FAR = "too_far"
    private const val REASON_WALKING = "walking"
    private const val REASON_SAME_POINT = "same_point"
}
