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
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.plan.PlanAction
import com.uaybalam.gaia.core.plan.PlanReducer
import com.uaybalam.gaia.core.plan.PlanResult
import com.uaybalam.gaia.core.plan.PlanTotals
import com.uaybalam.gaia.core.plan.ReducerContext
import com.uaybalam.gaia.core.plan.Rejection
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

    /** Runs an editor intent, and the plan action it asks for. */
    fun edit(intent: EditorIntent, canEdit: Boolean, user: UserPose?): EditOutcome {
        val before = session.state.value
        val ctx = EditContext(before.plan, catalog, before.snap, canEdit, user)
        val result = EditorReducer.reduce(before.editor, intent, ctx)
        log(result.events)
        session.update { it.copy(editor = result.state) }
        val action = result.action ?: return EditOutcome(result.notice)
        val applied = apply(action)
        if (applied.rejection == null) followUp(action, applied, canEdit, user)
        return EditOutcome(result.notice, applied.rejection)
    }

    private fun followUp(action: PlanAction, applied: PlanResult, canEdit: Boolean, user: UserPose?) {
        when (action) {
            is PlanAction.PlaceItem -> applied.newUid?.let { edit(EditorIntent.Placed(it), canEdit, user) }
            is PlanAction.DuplicateItem -> applied.newUid?.let { edit(EditorIntent.Select(it), canEdit, user) }
            is PlanAction.DeleteItem -> edit(EditorIntent.Deselect(DeselectReason.DELETED), canEdit, user)
            else -> Unit
        }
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
        session.update {
            val plan = it.plan.withContent(entry.content).copy(updatedAtMs = clock.epochMs())
            it.copy(plan = plan, undo = stack, totals = PlanTotals.of(plan, catalog))
        }
        logCost(session.state.value.totals)
        dropMissingSelection()
    }

    /** Undo can remove the item being moved or selected. */
    private fun dropMissingSelection() {
        val state = session.state.value
        val mode = state.editor.mode
        if (mode is EditorMode.Moving && state.plan.item(mode.uid) == null) edit(EditorIntent.Cancel, true, null)
        val selected = session.state.value.editor.selectedUid ?: return
        if (session.state.value.plan.item(selected) == null) edit(EditorIntent.Deselect(DeselectReason.DELETED), true, null)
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
