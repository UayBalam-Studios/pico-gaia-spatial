package com.uaybalam.gaia.ui.stage.garden

import com.uaybalam.gaia.core.catalog.Catalog
import com.uaybalam.gaia.core.catalog.CatalogState
import com.uaybalam.gaia.core.editor.EditorMode
import com.uaybalam.gaia.core.editor.EditorState
import com.uaybalam.gaia.core.garden.AlignState
import com.uaybalam.gaia.core.garden.AlignStep
import com.uaybalam.gaia.core.garden.AlignmentFlow
import com.uaybalam.gaia.core.garden.MarkerId
import com.uaybalam.gaia.core.garden.UserPose
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.plan.PlanTotals
import com.uaybalam.gaia.data.catalog.CatalogSource
import com.uaybalam.gaia.domain.CloseReason
import com.uaybalam.gaia.domain.DockTool
import com.uaybalam.gaia.domain.GardenSession
import com.uaybalam.gaia.domain.GardenState
import com.uaybalam.gaia.domain.NoticeKey
import com.uaybalam.gaia.domain.PlanSession
import com.uaybalam.gaia.domain.SessionState
import com.uaybalam.gaia.ui.stage.garden.dock.AlignActions
import com.uaybalam.gaia.ui.stage.garden.dock.ItemActions
import com.uaybalam.gaia.ui.stage.garden.dock.SiteActions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** What the dock and the notice panel show. */
data class GardenUiState(
    val plan: Plan,
    val editor: EditorState,
    val totals: PlanTotals,
    val canUndo: Boolean,
    val canRedo: Boolean,
    val catalog: Catalog?,
    val catalogFailed: Boolean,
    val align: AlignState,
    val hasHeadPose: Boolean,
    val dockPinned: Boolean,
    val notice: NoticeKey?,
    val tool: DockTool,
    val fadeManual: Boolean,
    val showLabels: Boolean,
    val anchorsUnsaved: Boolean,
    val breakMinutes: Int?,
) {
    /** Until the plan is aligned with both markers, the current step replaces the tool panels (UI-15). */
    val showsAlignStep: Boolean
        get() = !AlignmentFlow.canEdit(align, plan) && align.step != AlignStep.NotStarted
}

/** GardenStage's state and intents (§5.3). Main thread. */
class GardenViewModel(
    private val session: GardenSession,
    private val plans: PlanSession,
    catalogs: CatalogSource,
    scope: CoroutineScope,
) {
    val state: StateFlow<GardenUiState> =
        combine(session.state, plans.state, catalogs.state, ::uiState)
            .stateIn(
                scope,
                SharingStarted.Eagerly,
                uiState(session.state.value, plans.state.value, catalogs.state.value),
            )

    /** The user on the plan, at `MINIMAP_HZ`. */
    val mapUser: StateFlow<UserPose?> = session.mapUser

    val alignActions =
        AlignActions(
            onRaise = session::groundUp,
            onLower = session::groundDown,
            onLooksRight = session::groundOk,
            onHere = session::here,
            onBack = session::alignBack,
            onLabel = { marker: MarkerId, label: String -> session.chooseLabel(marker, label) },
            onResidualTry = session::residualTry,
            onResidualUse = session::residualUse,
            onCancel = session::alignCancel,
            onPinchInstead = session::pinchInstead,
        )

    val siteActions =
        SiteActions(
            onRealign = session::realignMarkers,
            onChangeMarkers = session::changeMarkers,
            onGroundCheck = session::groundCheckAgain,
        )

    val itemActions =
        ItemActions(
            onMove = ::onMove,
            onBringHere = session::bringHere,
            onDuplicate = session::duplicate,
            onRotate = session::rotate,
            onRaise = session::raise,
            onDelete = session::delete,
            onNudge = session::nudge,
            onBuy = { session.buyFromDock(FIRST_LINK) },
        )

    init {
        // Selecting an item opens its card, and arming one opens the Add tool (FR-04).
        scope.launch {
            plans.state.map { (it.editor.selectedUid != null) to (it.editor.mode is EditorMode.Armed) }
                .distinctUntilChanged()
                .collect { (selected, armed) ->
                    if (session.state.value.dockTool == DockTool.PROBES) return@collect
                    if (armed) session.setDockTool(DockTool.ADD) else if (selected) session.setDockTool(DockTool.SELECT)
                }
        }
    }

    fun onLeave() = session.leaveGarden(CloseReason.USER)

    fun onTogglePin() = session.setDockPinned(!session.state.value.dockPinned)

    fun onUndo() = session.undo()

    fun onRedo() = session.redo()

    /** Leaving the Add tool ends an arming, so a later pinch can't place something by surprise. */
    fun onTool(next: DockTool) {
        if (next != DockTool.ADD && plans.state.value.editor.mode is EditorMode.Armed) session.cancel()
        session.setDockTool(next)
    }

    fun onArm(typeId: String) = session.arm(typeId)

    fun onHere() = session.here()

    fun onKeepPlacing(on: Boolean) = session.setKeepPlacing(on)

    fun onCancel() = session.cancel()

    fun onFadeItems(on: Boolean) = session.setFadeManual(on)

    fun onShowLabels(on: Boolean) = session.setShowLabels(on)

    /** Move again while MOVING cancels it (FR-10). */
    private fun onMove() {
        if (plans.state.value.editor.mode is EditorMode.Moving) session.cancel() else session.beginMove()
    }

    fun onDockPinched(pinching: Boolean) {
        session.dockBusy = pinching
    }

    fun onDockMeasured(widthDp: Float) {
        session.dockPanelWidthDp = widthDp
    }

    private fun uiState(garden: GardenState, plan: SessionState, catalog: CatalogState) =
        GardenUiState(
            plan = plan.plan,
            editor = plan.editor,
            totals = plan.totals,
            canUndo = plan.undo.canUndo,
            canRedo = plan.undo.canRedo,
            catalog = (catalog as? CatalogState.Ready)?.catalog,
            catalogFailed = catalog is CatalogState.Failed,
            align = garden.align,
            hasHeadPose = garden.hasHeadPose,
            dockPinned = garden.dockPinned,
            notice = garden.notice,
            tool = garden.dockTool,
            fadeManual = garden.fadeManual,
            showLabels = garden.showLabels,
            anchorsUnsaved = garden.anchorsUnsaved,
            breakMinutes = garden.breakMinutes,
        )

    private companion object {
        const val FIRST_LINK = 0
    }
}
