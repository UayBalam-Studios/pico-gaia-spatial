package com.uaybalam.gaia.domain

import com.uaybalam.gaia.core.catalog.Catalog
import com.uaybalam.gaia.core.catalog.CatalogState
import com.uaybalam.gaia.core.editor.DeselectReason
import com.uaybalam.gaia.core.editor.EditContext
import com.uaybalam.gaia.core.editor.EditorIntent
import com.uaybalam.gaia.core.editor.EditorMode
import com.uaybalam.gaia.core.editor.EditorNotice
import com.uaybalam.gaia.core.editor.EditorReducer
import com.uaybalam.gaia.core.editor.UndoEntry
import com.uaybalam.gaia.core.editor.UndoStack
import com.uaybalam.gaia.core.garden.UserPose
import com.uaybalam.gaia.core.ids.Clock
import com.uaybalam.gaia.core.ids.IdGen
import com.uaybalam.gaia.core.log.Evt
import com.uaybalam.gaia.core.plan.PinKind
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.plan.PlanAction
import com.uaybalam.gaia.core.plan.PlanContent
import com.uaybalam.gaia.core.plan.PlanReducer
import com.uaybalam.gaia.core.plan.PlanResult
import com.uaybalam.gaia.core.plan.PlanTotals
import com.uaybalam.gaia.core.plan.PlotEvents
import com.uaybalam.gaia.core.plan.ReducerContext
import com.uaybalam.gaia.core.plan.Rejection
import com.uaybalam.gaia.core.plan.SiteFrame
import com.uaybalam.gaia.core.settings.AppSettings
import com.uaybalam.gaia.data.catalog.CatalogSource
import com.uaybalam.gaia.log.GaiaLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** What an edit asks the caller to show. */
class EditOutcome(val notice: EditorNotice? = null, val rejection: Rejection? = null)

/**
 * Turns intents into plan changes (§5.3): runs the pure reducers, keeps undo and the totals, and logs each reducer's
 * events. Every accepted action recomputes the totals. Main thread.
 */
class SessionCoordinator(
    private val session: PlanSession,
    private val catalogs: CatalogSource,
    private val ids: IdGen,
    private val clock: Clock,
    private val settings: SettingsSession,
    scope: CoroutineScope,
    private val pinLabel: (PinKind) -> String = PinKind::defaultLabel,
) {
    private val catalog: Catalog
        get() = (catalogs.state.value as? CatalogState.Ready)?.catalog ?: EMPTY_CATALOG

    init {
        scope.launch {
            catalogs.state.collect { state ->
                if (state is CatalogState.Ready) {
                    session.update { it.copy(totals = PlanTotals.of(it.plan, state.catalog)) }
                }
            }
        }
        scope.launch { settings.state.collect(::applySettings) }
    }

    /** Runs an editor intent, and the plan action it asks for. [fresh] is false while the alignment is stale (FR-17). */
    fun edit(intent: EditorIntent, canEdit: Boolean, user: UserPose?, fresh: Boolean = true): EditOutcome {
        val before = session.state.value
        val ctx = EditContext(before.plan, catalog, before.snap, canEdit, user, SiteFrame.psi0(before.plan.plot), fresh, clock.elapsedMs(), pinLabel)
        val result = EditorReducer.reduce(before.editor, intent, ctx)
        log(result.events)
        session.update { it.copy(editor = result.state) }
        val action = result.action ?: return EditOutcome(result.notice)
        val applied = apply(action)
        if (applied.rejection == null) followUp(action, applied, canEdit, user, fresh)
        return EditOutcome(result.notice, applied.rejection)
    }

    private fun followUp(action: PlanAction, applied: PlanResult, canEdit: Boolean, user: UserPose?, fresh: Boolean) {
        val next =
            when (action) {
                is PlanAction.PlaceItem -> applied.newUid?.let(EditorIntent::Placed)
                is PlanAction.DuplicateItem -> applied.newUid?.let(EditorIntent::Select)
                is PlanAction.DeleteItem -> EditorIntent.Deselect(DeselectReason.DELETED)
                is PlanAction.AddPin -> applied.newPinUid?.let(EditorIntent::SelectPin)
                is PlanAction.SetBoundary -> EditorIntent.WalkFinished
                is PlanAction.InsertVertex, is PlanAction.DeleteVertex -> EditorIntent.CornersRenumbered
                else -> null
            }
        next?.let { edit(it, canEdit, user, fresh) }
    }

    /** Applies a plan action through the reducer, recording it for undo when it's a content action. */
    fun apply(action: PlanAction): PlanResult {
        val before = session.state.value
        val result = PlanReducer.reduce(before.plan, action, ReducerContext(catalog, ids, clock))
        log(result.events)
        result.newUid?.let { session.placedAtMs[it] = clock.elapsedMs() }
        result.rejection?.let { rejection ->
            if (result.events.isEmpty()) GaiaLog.evt("intent_ignored", "reason" to rejection.name.lowercase())
            return result
        }
        if (result.plan === before.plan) return result
        val totals = PlanTotals.of(result.plan, catalog)
        session.update { it.copy(plan = result.plan, undo = it.undo.record(before.plan.content, action), totals = totals) }
        if (action.undoName != null || (action is PlanAction.SetRegion && action.region != before.plan.region)) logCost(totals)
        return result
    }

    fun undo() {
        val state = session.state.value
        restore("undo", state.undo.undone(state.plan.content))
    }

    fun redo() {
        val state = session.state.value
        restore("redo", state.undo.redone(state.plan.content))
    }

    private fun restore(event: String, step: Pair<UndoStack, UndoEntry>?) {
        val (stack, entry) = step ?: return
        GaiaLog.evt(event, "action" to entry.action)
        log(PlotEvents.changed(session.state.value.plan.plot, entry.content.plot))
        session.update {
            val plan = it.plan.withContent(entry.content).copy(updatedAtMs = clock.epochMs())
            it.copy(plan = plan, undo = stack, totals = PlanTotals.of(plan, catalog))
        }
        logCost(session.state.value.totals)
        dropMissingSelection()
    }

    /** Undo can remove the item being moved or selected, or change which corners exist. */
    private fun dropMissingSelection() {
        val state = session.state.value
        val mode = state.editor.mode
        if (mode is EditorMode.Moving && state.plan.item(mode.uid) == null) edit(EditorIntent.Cancel, true, null)
        val corners = state.plan.plot.vertices.size
        val corner = state.editor.selectedCorner
        val edge = state.editor.selectedEdge
        val moving = (mode as? EditorMode.MovingCorner)?.index
        if (listOfNotNull(corner, edge, moving).any { it >= corners }) edit(EditorIntent.CornersRenumbered, true, null)
        val pin = session.state.value.editor.selectedPinUid
        if (pin != null && session.state.value.plan.pins.none { it.uid == pin }) {
            session.update { it.copy(editor = it.editor.copy(selectedPinUid = null)) }
        }
        val selected = session.state.value.editor.selectedUid ?: return
        if (session.state.value.plan.item(selected) == null) edit(EditorIntent.Deselect(DeselectReason.DELETED), true, null)
    }

    /** A boundary edit from the Plot pane, which the garden may be open behind, so its selected corner can stop existing (UI-06). */
    fun applyPlot(action: PlanAction): PlanResult {
        val result = apply(action)
        if (result.rejection == null) dropMissingSelection()
        return result
    }

    /** A snapshot's content (FR-35): one undo step that keeps the site; the selection goes if its item did. */
    fun restoreContent(content: PlanContent): PlanResult {
        val result = apply(PlanAction.RestoreContent(content))
        if (result.rejection == null) dropMissingSelection()
        return result
    }

    /** Clear all items: one undo step (FR-11). */
    fun clearItems() {
        if (apply(PlanAction.ClearItems).rejection == null) dropMissingSelection()
    }

    /**
     * Another plan opens (FR-35): a new undo stack, nothing selected, and Settings' units and region written into it, because
     * Settings win over what the file says (FR-39). `SetUnits` and `SetRegion` don't move `updatedAtMs`.
     */
    fun replacePlan(plan: Plan) {
        val current = settings.state.value
        val opened = plan.copy(units = current.units, region = current.region)
        session.placedAtMs.clear()
        session.update { SessionState(opened, totals = PlanTotals.of(opened, catalog), snap = current.snap, ready = true) }
        if (catalogs.state.value is CatalogState.Ready) logCost(session.state.value.totals)
    }

    /** Settings apply live (FR-39), and units and region also go into the open plan so its file carries them. */
    private fun applySettings(current: AppSettings) {
        val state = session.state.value
        if (!state.ready) return
        if (state.plan.units != current.units) apply(PlanAction.SetUnits(current.units))
        if (state.plan.region != current.region) apply(PlanAction.SetRegion(current.region))
        if (state.snap != current.snap) session.update { it.copy(snap = current.snap) }
    }

    private fun logCost(totals: PlanTotals) {
        GaiaLog.evt("cost_total", "region" to totals.region, "amount" to totals.total, "count" to totals.count)
    }

    private fun log(events: List<Evt>) = events.forEach(GaiaLog::emit)

    private companion object {
        val EMPTY_CATALOG = Catalog(emptyList())
    }
}
