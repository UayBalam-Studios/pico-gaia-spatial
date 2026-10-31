package com.uaybalam.gaia.core.editor

import com.uaybalam.gaia.core.catalog.Catalog
import com.uaybalam.gaia.core.config.GardenConfig
import com.uaybalam.gaia.core.garden.PlaceMath
import com.uaybalam.gaia.core.garden.UserPose
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.log.Evt
import com.uaybalam.gaia.core.plan.MoveHow
import com.uaybalam.gaia.core.plan.PlaceSource
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.plan.PlanAction

/** What the editor needs to know about the world. */
class EditContext(
    val plan: Plan,
    val catalog: Catalog,
    val snap: SnapSettings,
    /** False in the garden until the plan is ALIGNED with both markers (FR-04); true with the Stage closed. */
    val canEdit: Boolean,
    /** Where the user stands, in plan meters; null without a fresh head pose (FR-30). */
    val user: UserPose?,
    /** The site frame's turn, 0 until Phase 4's boundaries. */
    val psi0Deg: Double = 0.0,
)

/** Why the deselection happened (`item_deselected reason`). */
enum class DeselectReason(val evt: String) {
    GROUND("ground"),
    CANCEL("cancel"),
    DELETED("deleted"),
    MODE("mode"),
}

/** User intents the editor understands (FR-04, FR-09–FR-11, SP-06). Positions are plan meters. */
sealed interface EditorIntent {
    data class Arm(val typeId: String) : EditorIntent

    data class SetKeepPlacing(val on: Boolean) : EditorIntent

    data object Cancel : EditorIntent

    data class GroundTap(val p: Vec2) : EditorIntent

    /** A pinch on an item. [hit] is the point under the pinch, when the SDK reported one. */
    data class ItemTap(val uid: String, val hit: Vec2?) : EditorIntent

    data class Select(val uid: String) : EditorIntent

    data class Deselect(val reason: DeselectReason) : EditorIntent

    data object PlaceHere : EditorIntent

    data class Placed(val uid: String) : EditorIntent

    data object BeginMove : EditorIntent

    data object BringHere : EditorIntent

    data class NudgeBy(val dir: NudgeDir) : EditorIntent

    data class Rotate(val deltaDeg: Double) : EditorIntent

    data class Raise(val up: Boolean) : EditorIntent

    data object Duplicate : EditorIntent

    data object Delete : EditorIntent

    data class DragStart(val uid: String) : EditorIntent

    data class DragBy(val dx: Double, val dz: Double) : EditorIntent

    data object DragEnd : EditorIntent
}

/** A notice the editor asks for (UI-22). */
enum class EditorNotice { TOO_FAR }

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
            EditorIntent.Cancel -> cancel(state)
            is EditorIntent.GroundTap -> groundTap(state, intent.p, ctx)
            is EditorIntent.ItemTap -> itemTap(state, intent, ctx)
            is EditorIntent.Select -> select(state, intent.uid, ctx)
            is EditorIntent.Deselect -> deselect(state, intent.reason)
            EditorIntent.PlaceHere -> placeHere(state, ctx)
            is EditorIntent.Placed -> placed(state, intent.uid, ctx)
            EditorIntent.BeginMove -> beginMove(state)
            EditorIntent.BringHere -> bringHere(state, ctx)
            is EditorIntent.NudgeBy -> nudge(state, intent.dir, ctx)
            is EditorIntent.Rotate -> onSelected(state) { PlanAction.RotateItem(it, intent.deltaDeg) }
            is EditorIntent.Raise ->
                onSelected(state) {
                    PlanAction.RaiseItem(it, if (intent.up) GardenConfig.DY_STEP_M else -GardenConfig.DY_STEP_M)
                }
            EditorIntent.Duplicate -> onSelected(state) { PlanAction.DuplicateItem(it, ctx.snap) }
            EditorIntent.Delete -> onSelected(state) { PlanAction.DeleteItem(it) }
            is EditorIntent.DragStart -> dragStart(state, intent.uid, ctx)
            is EditorIntent.DragBy -> dragBy(state, intent)
            EditorIntent.DragEnd -> dragEnd(state, ctx)
        }
    }

    /** Everything that edits waits for the alignment; a selection from the window's list and Cancel don't. */
    private fun needsAlignment(intent: EditorIntent): Boolean =
        when (intent) {
            EditorIntent.Cancel,
            is EditorIntent.SetKeepPlacing,
            is EditorIntent.Select,
            is EditorIntent.Deselect,
            is EditorIntent.Placed,
            is EditorIntent.DragBy,
            EditorIntent.DragEnd,
            -> false
            else -> true
        }

    private fun arm(state: EditorState, intent: EditorIntent.Arm): EditorResult {
        if (state.mode == EditorMode.Armed(intent.typeId)) {
            return toIdle(state, listOf(Evt("item_disarmed", "reason" to "toggle")))
        }
        val events = ArrayList<Evt>()
        if (state.mode is EditorMode.Armed) events += Evt("item_disarmed", "reason" to "mode")
        state.selectedUid?.let { events += Evt("item_deselected", "reason" to DeselectReason.MODE.evt) }
        val next = EditorMode.Armed(intent.typeId)
        events += Evt("item_armed", "type" to intent.typeId, "keep" to state.keepPlacing)
        events += modeChanged(state.mode, next)
        return EditorResult(state.copy(mode = next, selectedUid = null), events = events)
    }

    private fun cancel(state: EditorState): EditorResult =
        when (state.mode) {
            EditorMode.Idle -> deselect(state, DeselectReason.CANCEL)
            is EditorMode.Armed -> toIdle(state, listOf(Evt("item_disarmed", "reason" to "cancel")))
            is EditorMode.Moving, is EditorMode.Dragging -> toIdle(state, emptyList())
        }

    private fun groundTap(state: EditorState, p: Vec2, ctx: EditContext): EditorResult =
        when (val mode = state.mode) {
            EditorMode.Idle -> deselect(state, DeselectReason.GROUND)
            is EditorMode.Armed -> placeAt(state, mode.typeId, p, ctx)
            is EditorMode.Moving -> moveTo(state, mode.uid, p, ctx)
            is EditorMode.Dragging -> EditorResult(state)
        }

    private fun itemTap(state: EditorState, intent: EditorIntent.ItemTap, ctx: EditContext): EditorResult {
        val hit = intent.hit ?: ctx.plan.item(intent.uid)?.position
        return when (val mode = state.mode) {
            EditorMode.Idle -> select(state, intent.uid, ctx)
            is EditorMode.Armed -> if (hit == null) EditorResult(state) else placeAt(state, mode.typeId, hit, ctx)
            is EditorMode.Moving -> if (hit == null) EditorResult(state) else moveTo(state, mode.uid, hit, ctx)
            is EditorMode.Dragging -> EditorResult(state)
        }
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
        return EditorResult(state.copy(mode = EditorMode.Idle, selectedUid = uid), events = events)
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
        return EditorResult(state.copy(mode = EditorMode.Idle, selectedUid = uid), events = events)
    }

    private fun deselect(state: EditorState, reason: DeselectReason): EditorResult {
        if (state.selectedUid == null) return EditorResult(state)
        val events = listOf(Evt("item_deselected", "reason" to reason.evt))
        return EditorResult(state.copy(selectedUid = null), events = events)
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

    private fun nudge(state: EditorState, dir: NudgeDir, ctx: EditContext): EditorResult {
        val uid = state.selectedUid ?: return EditorResult(state)
        val item = ctx.plan.item(uid) ?: return EditorResult(state)
        val heading = ctx.user?.headingDeg ?: NO_POSE_HEADING
        val p = Nudge.target(item.position, dir, heading, ctx.snap)
        return EditorResult(state, PlanAction.MoveItem(uid, p.x, p.z, MoveHow.NUDGE))
    }

    private fun onSelected(state: EditorState, action: (String) -> PlanAction): EditorResult {
        val uid = state.selectedUid ?: return EditorResult(state)
        return EditorResult(state, action(uid))
    }

    /** SP-06: an item drag works in IDLE and MOVING, and nothing else starts one. */
    private fun dragStart(state: EditorState, uid: String, ctx: EditContext): EditorResult {
        if (state.mode !is EditorMode.Idle && state.mode !is EditorMode.Moving) return EditorResult(state)
        val item = ctx.plan.item(uid) ?: return EditorResult(state)
        val next = EditorMode.Dragging(uid, item.x, item.z)
        val events = ArrayList<Evt>()
        events += modeChanged(state.mode, next)
        if (state.selectedUid != uid) events += Evt("item_selected", "uid" to uid, "type" to item.typeId)
        return EditorResult(state.copy(mode = next, selectedUid = uid), events = events)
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
        val p = mode.candidate(ctx.snap)
        return EditorResult(idle.state, PlanAction.MoveItem(mode.uid, p.x, p.z, MoveHow.DRAG), idle.events)
    }

    private fun toIdle(state: EditorState, events: List<Evt>): EditorResult =
        EditorResult(state.copy(mode = EditorMode.Idle), events = events + modeChanged(state.mode, EditorMode.Idle))

    private fun modeChanged(from: EditorMode, to: EditorMode) = Evt("mode_changed", "from" to from.name, "to" to to.name)

    /** Without a head pose, "forward" is the Stage's forward at open (FR-30). */
    private const val NO_POSE_HEADING = 270.0
}
