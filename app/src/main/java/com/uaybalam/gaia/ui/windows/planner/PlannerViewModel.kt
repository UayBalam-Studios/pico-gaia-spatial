package com.uaybalam.gaia.ui.windows.planner

import com.uaybalam.gaia.core.catalog.Catalog
import com.uaybalam.gaia.core.catalog.CatalogState
import com.uaybalam.gaia.core.editor.DeselectReason
import com.uaybalam.gaia.core.editor.EditorIntent
import com.uaybalam.gaia.core.editor.EditorState
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.plan.PlanTotals
import com.uaybalam.gaia.data.catalog.CatalogSource
import com.uaybalam.gaia.domain.GardenSession
import com.uaybalam.gaia.domain.GardenState
import com.uaybalam.gaia.domain.LinkCoordinator
import com.uaybalam.gaia.domain.OpenSource
import com.uaybalam.gaia.domain.PlanSession
import com.uaybalam.gaia.domain.SessionCoordinator
import com.uaybalam.gaia.domain.SessionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** What PlannerWindow shows: the same plan and selection the garden has (§5.3). */
data class PlannerUiState(
    val checklistVisible: Boolean,
    val openFailed: Boolean,
    val exitReminderPending: Boolean,
    val plan: Plan,
    val editor: EditorState,
    val totals: PlanTotals,
    val canUndo: Boolean,
    val canRedo: Boolean,
    val catalog: Catalog?,
    val catalogLoading: Boolean,
    val failedUrl: String?,
)

/** PlannerWindow's state and intents (§5.3). Main thread. */
class PlannerViewModel(
    private val session: GardenSession,
    plans: PlanSession,
    private val coordinator: SessionCoordinator,
    private val links: LinkCoordinator,
    catalogs: CatalogSource,
    scope: CoroutineScope,
) {
    val state: StateFlow<PlannerUiState> =
        combine(session.state, plans.state, catalogs.state, links.failedUrl, ::uiState)
            .stateIn(
                scope,
                SharingStarted.Eagerly,
                uiState(session.state.value, plans.state.value, catalogs.state.value, links.failedUrl.value),
            )

    fun onGoToGarden(source: OpenSource) = session.goToGarden(source)

    fun onChecklistReady() = session.acceptChecklist()

    fun onChecklistNotNow() = session.declineChecklist()

    fun onExitReminderShown() = session.onExitReminderShown()

    fun onOpenFailureShown() = session.onOpenFailureShown()

    fun onTryAgain() = session.retryOpen()

    fun onPlannerForeground() = session.onPlannerForeground()

    fun onUndo() = coordinator.undo()

    fun onRedo() = coordinator.redo()

    /** A row selects the item here and in the garden, which read the same plan session (UI-04). */
    fun onSelect(uid: String) {
        coordinator.edit(EditorIntent.Select(uid), canEdit = true, user = null)
    }

    /** Back and close return to the Summary pane, which deselects (FR-04). */
    fun onCloseItem() {
        coordinator.edit(EditorIntent.Deselect(DeselectReason.CANCEL), canEdit = true, user = null)
    }

    fun onClearItems() = coordinator.clearItems()

    fun onBuy(index: Int) = session.buyFromWindow(index)

    fun onLinkCopied() = links.onLinkCopied()

    fun onFailureClosed() = links.dismissFailure()

    private fun uiState(garden: GardenState, plan: SessionState, catalog: CatalogState, failedUrl: String?) =
        PlannerUiState(
            checklistVisible = garden.checklistVisible,
            openFailed = garden.openFailed,
            exitReminderPending = garden.exitReminderPending,
            plan = plan.plan,
            editor = plan.editor,
            totals = plan.totals,
            canUndo = plan.undo.canUndo,
            canRedo = plan.undo.canRedo,
            catalog = (catalog as? CatalogState.Ready)?.catalog,
            catalogLoading = catalog is CatalogState.Loading,
            failedUrl = failedUrl,
        )
}
