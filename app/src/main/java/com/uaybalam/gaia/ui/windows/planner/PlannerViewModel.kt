package com.uaybalam.gaia.ui.windows.planner

import androidx.compose.ui.graphics.ImageBitmap
import com.uaybalam.gaia.core.catalog.Catalog
import com.uaybalam.gaia.core.catalog.CatalogState
import com.uaybalam.gaia.core.editor.DeselectReason
import com.uaybalam.gaia.core.editor.EditorIntent
import com.uaybalam.gaia.core.editor.EditorState
import com.uaybalam.gaia.core.plan.NorthSource
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.plan.PlanAction
import com.uaybalam.gaia.core.plan.PlanIndex
import com.uaybalam.gaia.core.plan.PlanTotals
import com.uaybalam.gaia.core.plan.Rejection
import com.uaybalam.gaia.core.settings.AppSettings
import com.uaybalam.gaia.data.catalog.CatalogSource
import com.uaybalam.gaia.data.thumbs.ThumbnailRepository
import com.uaybalam.gaia.domain.AutoSaver
import com.uaybalam.gaia.domain.GardenSession
import com.uaybalam.gaia.domain.GardenState
import com.uaybalam.gaia.domain.LinkCoordinator
import com.uaybalam.gaia.domain.OpenSource
import com.uaybalam.gaia.domain.PlanLibrary
import com.uaybalam.gaia.domain.PlanRules
import com.uaybalam.gaia.domain.PlanSession
import com.uaybalam.gaia.domain.RulesState
import com.uaybalam.gaia.domain.SessionCoordinator
import com.uaybalam.gaia.domain.SessionState
import com.uaybalam.gaia.domain.SunSession
import com.uaybalam.gaia.domain.SettingsSession
import com.uaybalam.gaia.ui.windows.planner.inspector.PlansActions
import com.uaybalam.gaia.ui.windows.planner.inspector.PlotActions
import com.uaybalam.gaia.ui.windows.planner.inspector.SettingsActions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Which pane the Inspector shows beside Summary and the Item pane (UI-01). */
enum class InspectorPane { SUMMARY, PLOT, PLANS, SETTINGS }

/** The Plans and Settings panes' data, and a failed save to tell the user about (F13). */
data class LibraryUiState(
    val pane: InspectorPane,
    val settings: AppSettings,
    val index: PlanIndex,
    val saveFailed: Boolean,
)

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
    val rules: RulesState,
)

/** PlannerWindow's state and intents (§5.3). Main thread. */
class PlannerViewModel(
    private val session: GardenSession,
    plans: PlanSession,
    private val coordinator: SessionCoordinator,
    private val saver: AutoSaver,
    private val library: PlanLibrary,
    private val settings: SettingsSession,
    private val links: LinkCoordinator,
    catalogs: CatalogSource,
    rules: PlanRules,
    thumbnails: ThumbnailRepository,
    private val sun: SunSession,
    private val pane: MutableStateFlow<InspectorPane>,
    private val warningsRequest: MutableStateFlow<Boolean>,
    private val scope: CoroutineScope,
) {
    private val _plotError = MutableStateFlow<Rejection?>(null)

    /** The catalog's thumbnails by type id. */
    val thumbs: StateFlow<Map<String, ImageBitmap>> = thumbnails.state

    /** The sun's time zone offset, for the Plot pane's D-42 note. */
    fun zoneOffsetSeconds(): Int = sun.zoneOffsetSeconds()

    /** The Summary pane should bring the warnings into view, once (UI-14). */
    val warningsAsked: StateFlow<Boolean> = warningsRequest.asStateFlow()


    /** A boundary edit the Plot pane's fields couldn't make, to say why (F13). */
    val plotError: StateFlow<Rejection?> = _plotError.asStateFlow()

    val libraryState: StateFlow<LibraryUiState> =
        combine(pane, settings.state, library.index, saver.saveFailed, ::LibraryUiState)
            .stateIn(
                scope,
                SharingStarted.Eagerly,
                LibraryUiState(pane.value, settings.state.value, library.index.value, saver.saveFailed.value),
            )

    val plansActions =
        PlansActions(
            onBack = ::onBackToSummary,
            onRename = library::rename,
            onNew = library::create,
            onDuplicate = library::duplicate,
            onDelete = library::delete,
            onOpen = library::open,
        )

    val plotActions =
        PlotActions(
            onBack = ::onBackToSummary,
            onRect = { w, d -> applyPlot(PlanAction.SetRect(w, d)) },
            onClear = { applyPlot(PlanAction.ClearBoundary) },
            onEdgeLength = { edge, length -> applyPlot(PlanAction.SetEdgeLength(edge, length)) },
            onLocation = { applyPlot(PlanAction.SetLocation(it)) },
            onNorth = { applyPlot(PlanAction.SetNorth(it, NorthSource.TYPED)) },
        )

    val settingsActions =
        SettingsActions(
            onBack = ::onBackToSummary,
            onChecklistMode = settings::setChecklistMode,
            onBreakMinutes = settings::setBreakMinutes,
            onDockFollow = settings::setDockFollow,
            onFadeWalking = settings::setFadeWalking,
            onShowLabels = settings::setShowLabels,
            onSnapOn = settings::setSnapOn,
            onReduceMotion = settings::setReduceMotion,
            onUnits = settings::setUnits,
            onGridStep = settings::setGridStep,
            onLabelScale = settings::setLabelScale,
            onRegion = settings::setRegion,
        )

    val state: StateFlow<PlannerUiState> =
        combine(session.state, plans.state, catalogs.state, links.failedUrl, rules.state, ::uiState)
            .stateIn(
                scope,
                SharingStarted.Eagerly,
                uiState(session.state.value, plans.state.value, catalogs.state.value, links.failedUrl.value, rules.state.value),
            )

    fun onGoToGarden(source: OpenSource) = session.goToGarden(source)

    fun onChecklistReady() = session.acceptChecklist()

    fun onChecklistNotNow() = session.declineChecklist()

    /** The name button always opens Plans. */
    fun onOpenPlans() = showPane(InspectorPane.PLANS)

    /** The plot chip opens the Plot pane (UI-02). */
    fun onOpenPlot() = showPane(InspectorPane.PLOT)

    /** The footer's warnings chip: the Summary pane, which scrolls to them (UI-14). */
    fun onShowWarnings() {
        showPane(InspectorPane.SUMMARY)
        warningsRequest.value = true
    }

    fun onWarningsShown() {
        warningsRequest.value = false
    }

    fun onPlotErrorShown() {
        _plotError.value = null
    }

    private fun applyPlot(action: PlanAction) {
        _plotError.value = coordinator.applyPlot(action).rejection
    }

    /** A header button opens its pane, or closes it if it's open (UI-02). */
    fun onTogglePlans() = togglePane(InspectorPane.PLANS)

    fun onToggleSettings() = togglePane(InspectorPane.SETTINGS)

    fun onBackToSummary() {
        pane.value = InspectorPane.SUMMARY
    }

    private fun togglePane(target: InspectorPane) {
        if (pane.value == target) onBackToSummary() else showPane(target)
    }

    /** A pane's back button returns to Summary (UI-01), so any selection ends here. */
    private fun showPane(target: InspectorPane) {
        pane.value = target
        coordinator.edit(EditorIntent.Deselect(DeselectReason.CANCEL), canEdit = true, user = null)
    }

    fun onSaveFailureShown() = saver.onSaveFailureShown()

    fun onExitReminderShown() = session.onExitReminderShown()

    fun onOpenFailureShown() = session.onOpenFailureShown()

    fun onTryAgain() = session.retryOpen()

    fun onPlannerForeground() = session.onPlannerForeground()

    /** SP-11: the window going to the background flushes autosave, which also covers closing it. */
    fun onPlannerBackground() {
        scope.launch { saver.flush() }
    }

    fun onUndo() = coordinator.undo()

    fun onRedo() = coordinator.redo()

    /** A row selects the item here and in the garden, which read the same plan session (UI-04). */
    fun onSelect(uid: String) {
        pane.value = InspectorPane.SUMMARY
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

    private fun uiState(garden: GardenState, plan: SessionState, catalog: CatalogState, failedUrl: String?, rules: RulesState) =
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
            catalogLoading = catalog is CatalogState.Loading || !plan.ready,
            failedUrl = failedUrl,
            rules = rules,
        )
}
