package com.uaybalam.gaia.ui.stage.garden

import androidx.compose.ui.graphics.ImageBitmap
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
import com.uaybalam.gaia.core.tour.TourId
import com.uaybalam.gaia.data.catalog.CatalogSource
import com.uaybalam.gaia.data.thumbs.ThumbnailRepository
import com.uaybalam.gaia.domain.CloseReason
import com.uaybalam.gaia.domain.DockTool
import com.uaybalam.gaia.domain.GardenSession
import com.uaybalam.gaia.domain.GardenState
import com.uaybalam.gaia.domain.GroundSession
import com.uaybalam.gaia.domain.GroundState
import com.uaybalam.gaia.domain.NoticeKey
import com.uaybalam.gaia.domain.PlanRules
import com.uaybalam.gaia.domain.PlanSession
import com.uaybalam.gaia.domain.RulesState
import com.uaybalam.gaia.domain.SessionState
import com.uaybalam.gaia.domain.SunSession
import com.uaybalam.gaia.domain.SunState
import com.uaybalam.gaia.domain.TourSession
import com.uaybalam.gaia.ui.stage.garden.dock.AlignActions
import com.uaybalam.gaia.ui.stage.garden.dock.BoundaryActions
import com.uaybalam.gaia.ui.stage.garden.dock.ItemActions
import com.uaybalam.gaia.ui.stage.garden.dock.MeasureActions
import com.uaybalam.gaia.ui.stage.garden.dock.PinActions
import com.uaybalam.gaia.ui.stage.garden.dock.SiteActions
import com.uaybalam.gaia.ui.stage.garden.dock.SunActions
import com.uaybalam.gaia.domain.GardenMenuAction
import com.uaybalam.gaia.domain.PickAction
import com.uaybalam.gaia.domain.QuickAction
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
    /** The item whose quick menu shows (2026-11-25), while it's selected and nothing else is going on. */
    val quickMenuUid: String? = null,
    /** The items the item picker lists (2026-11-27), nearest first, while it shows; null when it doesn't. */
    val pickerUids: List<String>? = null,
    /** Hide plan is on (2026-11-27). */
    val planHidden: Boolean = false,
    /** "Dock follows me" is on: the top bar shows Pin dock; off (the default), Bring here. */
    val dockFollows: Boolean = false,
    /** The garden menu is open (2026-11-27). */
    val gardenMenuOpen: Boolean = false,
    val notice: NoticeKey?,
    val tool: DockTool,
    val fadeManual: Boolean,
    val showLabels: Boolean,
    val anchorsUnsaved: Boolean,
    val breakMinutes: Int?,
    val rules: RulesState,
    val sun: SunState,
    val ground: GroundState,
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
    rules: PlanRules,
    thumbnails: ThumbnailRepository,
    sun: SunSession,
    private val ground: GroundSession,
    tours: TourSession,
    scope: CoroutineScope,
) {
    val state: StateFlow<GardenUiState> =
        combine(session.state, plans.state, catalogs.state, rules.state, combine(sun.state, ground.state, ::Pair)) { garden, plan, catalog, ruled, around ->
            uiState(garden, plan, catalog, ruled, around.first, around.second)
        }.stateIn(
            scope,
            SharingStarted.Eagerly,
            uiState(session.state.value, plans.state.value, catalogs.state.value, rules.state.value, sun.state.value, ground.state.value),
        )

    /** The catalog's thumbnails by type id. */
    val thumbs: StateFlow<Map<String, ImageBitmap>> = thumbnails.state

    /** The user on the plan, at `MINIMAP_HZ`. */
    val mapUser: StateFlow<UserPose?> = session.mapUser

    val alignActions =
        AlignActions(
            onRaise = session::groundUp,
            onLower = session::groundDown,
            onLooksRight = session::groundOk,
            onBack = session::alignBack,
            onLabel = { marker: MarkerId, label: String -> session.chooseLabel(marker, label) },
            onCancel = session::alignCancel,
            onPinchInstead = session::pinchInstead,
            onPickCorners = session::pickCorners,
            onSideUpdate = session::sideUpdate,
            onSideKeep = session::sideKeep,
        )

    val siteActions =
        SiteActions(
            onRealign = session::realignMarkers,
            onRealignCorners = session::realignCorners,
            onChangeMarkers = session::changeMarkers,
            onGroundCheck = session::groundCheckAgain,
            onDetectGround = ground::setDetect,
            onTour = { tours.start(TourId.GARDEN) },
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
            onSquare = session::squareToEdge,
            onBuy = { session.buyFromDock(FIRST_LINK) },
        )

    val boundaryActions =
        BoundaryActions(
            onWalk = session::beginWalk,
            onCornerAtFeet = session::cornerAtFeet,
            onUndoCorner = session::undoCorner,
            onFinish = session::finishWalk,
            onCancelWalk = session::cancel,
            onSelectEdge = session::selectEdge,
            onEdgeLength = session::typeEdgeLength,
            onFence = session::fenceEdge,
            onMoveCorner = ::onMoveCorner,
            onDeleteCorner = session::deleteCorner,
            onFit = session::fitBoundary,
        )

    val measureActions = MeasureActions(onFromFeet = session::measureFromFeet, onClearAll = session::clearMeasures)

    val pinActions =
        PinActions(
            onKind = session::choosePin,
            onSelect = session::selectPin,
            onRename = session::renamePin,
            onDelete = session::deletePin,
        )

    val sunActions =
        SunActions(
            onMode = session::setSunMode,
            onDay = { session.setSunDate(it) },
            onToday = { session.setSunDate(null) },
            onMinute = session::setSunMinute,
            onShadows = session::setSunShadows,
            onFacingNorth = session::faceNorth,
            onLocation = session::setLocation,
        )

    init {
        // Selecting something opens its panel, and arming an item opens the Add tool (FR-04).
        scope.launch {
            plans.state.map { toolFor(it.editor) }
                .distinctUntilChanged()
                .collect { tool ->
                    if (tool != null && session.state.value.dockTool != DockTool.PROBES) session.setDockTool(tool)
                }
        }
    }

    fun onLeave() = session.leaveGarden(CloseReason.USER)

    fun onTogglePin() = session.setDockPinned(!session.state.value.dockPinned)

    fun onFaceDock() = session.faceDock()

    fun onBringDock() = session.bringDock()

    fun onHidePlan() = session.togglePlanHidden()

    fun onBringStepCard() = session.bringStepCard()

    fun onPickAction(action: PickAction, uid: String?) = session.pickAction(action, uid)

    fun onGardenMenu(action: GardenMenuAction) = session.gardenMenuAction(action)

    fun onQuickAction(action: QuickAction) = session.quickAction(action)

    fun onUndo() = session.undo()

    fun onRedo() = session.redo()

    private fun toolFor(editor: EditorState): DockTool? =
        when {
            editor.mode is EditorMode.Armed -> DockTool.ADD
            editor.selectedUid != null -> DockTool.SELECT
            editor.selectedCorner != null -> DockTool.BOUNDARY
            editor.selectedPinUid != null -> DockTool.PINS
            else -> null
        }

    fun onTool(next: DockTool) = session.chooseTool(next)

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

    /** The same for Move corner. */
    private fun onMoveCorner() {
        if (plans.state.value.editor.mode is EditorMode.MovingCorner) session.cancel() else session.beginMoveCorner()
    }

    fun onDockPinched(pinching: Boolean) {
        session.dockBusy = pinching
    }

    fun onDockMeasured(widthDp: Float) {
        session.dockPanelWidthDp = widthDp
    }

    private fun uiState(garden: GardenState, plan: SessionState, catalog: CatalogState, rules: RulesState, sun: SunState, ground: GroundState) =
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
            quickMenuUid = garden.quickMenu?.uid?.takeIf { plan.editor.selectedUid == it && plan.editor.mode == EditorMode.Idle },
            pickerUids =
                garden.itemPicker?.uids?.takeIf { plan.editor.mode == EditorMode.Idle && !garden.planHidden && garden.quickMenu == null },
            planHidden = garden.planHidden,
            dockFollows = garden.dockFollows,
            gardenMenuOpen = garden.gardenMenu != null,
            notice = garden.notice,
            tool = garden.dockTool,
            fadeManual = garden.fadeManual,
            showLabels = garden.showLabels,
            anchorsUnsaved = garden.anchorsUnsaved,
            breakMinutes = garden.breakMinutes,
            rules = rules,
            sun = sun,
            ground = ground,
        )

    private companion object {
        const val FIRST_LINK = 0
    }
}
