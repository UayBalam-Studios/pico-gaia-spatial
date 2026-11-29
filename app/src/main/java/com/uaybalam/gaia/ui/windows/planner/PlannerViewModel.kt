package com.uaybalam.gaia.ui.windows.planner

import androidx.compose.ui.graphics.ImageBitmap
import com.uaybalam.gaia.config.PlatformConfig
import com.uaybalam.gaia.config.PreviewClip
import com.uaybalam.gaia.config.PreviewMode
import com.uaybalam.gaia.core.catalog.Catalog
import com.uaybalam.gaia.core.catalog.CatalogItem
import com.uaybalam.gaia.core.catalog.CatalogState
import com.uaybalam.gaia.core.config.EditorConfig
import com.uaybalam.gaia.core.editor.DeselectReason
import com.uaybalam.gaia.core.editor.EditorIntent
import com.uaybalam.gaia.core.editor.EditorMode
import com.uaybalam.gaia.core.editor.EditorState
import com.uaybalam.gaia.core.editor.NudgeDir
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.map.MapTransform
import com.uaybalam.gaia.core.preview.DioramaTransform
import com.uaybalam.gaia.core.plan.MapView
import com.uaybalam.gaia.core.plan.NorthSource
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.plan.PlanAction
import com.uaybalam.gaia.core.plan.PlanIndex
import com.uaybalam.gaia.core.plan.PlanTotals
import com.uaybalam.gaia.core.importing.ImportError
import com.uaybalam.gaia.core.plan.Rejection
import com.uaybalam.gaia.core.plan.Snapshot
import com.uaybalam.gaia.core.settings.AppLanguage
import com.uaybalam.gaia.core.settings.AppSettings
import com.uaybalam.gaia.core.tour.TourId
import com.uaybalam.gaia.data.catalog.CatalogSource
import com.uaybalam.gaia.data.plans.PlanThumbnails
import com.uaybalam.gaia.data.thumbs.ThumbnailRepository
import com.uaybalam.gaia.domain.AutoSaver
import com.uaybalam.gaia.domain.GardenSession
import com.uaybalam.gaia.domain.GardenState
import com.uaybalam.gaia.domain.IndoorDisplay
import com.uaybalam.gaia.domain.IndoorView
import com.uaybalam.gaia.domain.InspectorPane
import com.uaybalam.gaia.domain.InspectorPanes
import com.uaybalam.gaia.domain.ViewTarget
import com.uaybalam.gaia.ui.windows.planner.preview.PreviewActions
import com.uaybalam.gaia.domain.LanguageSession
import com.uaybalam.gaia.domain.LinkCoordinator
import com.uaybalam.gaia.domain.OpenSource
import com.uaybalam.gaia.domain.PlanLibrary
import com.uaybalam.gaia.domain.PlanRules
import com.uaybalam.gaia.domain.PlanSession
import com.uaybalam.gaia.domain.RulesState
import com.uaybalam.gaia.domain.SessionCoordinator
import com.uaybalam.gaia.domain.SessionState
import com.uaybalam.gaia.domain.SunSession
import com.uaybalam.gaia.domain.TourSession
import com.uaybalam.gaia.domain.SettingsSession
import com.uaybalam.gaia.domain.SnapshotLibrary
import com.uaybalam.gaia.domain.ExportOutcome
import com.uaybalam.gaia.domain.PlanExport
import com.uaybalam.gaia.domain.PlanImports
import com.uaybalam.gaia.domain.BoundaryImport
import com.uaybalam.gaia.domain.BoundaryPreview
import com.uaybalam.gaia.ui.windows.planner.inspector.AddActions
import com.uaybalam.gaia.ui.windows.planner.inspector.ItemActions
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

/** The Plans and Settings panes' data, and a failed save to tell the user about (F13). */
data class LibraryUiState(
    val pane: InspectorPane,
    val settings: AppSettings,
    val index: PlanIndex,
    val saveFailed: Boolean,
)

/** What PlannerWindow shows: the same plan and selection the garden has (§5.3). */
data class PlannerUiState(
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
    languages: LanguageSession,
    private val links: LinkCoordinator,
    catalogs: CatalogSource,
    rules: PlanRules,
    thumbnails: ThumbnailRepository,
    private val sun: SunSession,
    private val snapshots: SnapshotLibrary,
    private val export: PlanExport,
    private val planImports: PlanImports,
    private val boundaryImport: BoundaryImport,
    private val planThumbs: PlanThumbnails,
    private val indoor: IndoorView,
    display: IndoorDisplay,
    onMapDrawn: (Long, Int) -> Unit,
    private val panes: InspectorPanes,
    private val warningsRequest: MutableStateFlow<Boolean>,
    private val tours: TourSession,
    private val scope: CoroutineScope,
) {
    private val _plotError = MutableStateFlow<Rejection?>(null)

    /** The catalog's thumbnails by type id. */
    val thumbs: StateFlow<Map<String, ImageBitmap>> = thumbnails.state

    /** Settings' Language. */
    val language: StateFlow<AppLanguage?> = languages.choice

    /** Which main area shows (D-47): the 3D preview or the 2D map. */
    val previewMode: StateFlow<PreviewMode> = display.mode

    /** How deep the diorama may be (FR-43). */
    val previewDepthM: StateFlow<Double> = display.depthM

    /** Whether the diorama shows through a portal the main area's size. */
    val previewClip: StateFlow<PreviewClip> = display.clip

    /** The garden is in its own volume: the window is narrow, with no main area. */
    val inVolume: StateFlow<Boolean> = display.inVolume

    /** The main area's view, live while a drag turns or pans it. */
    val view: StateFlow<MapView> = indoor.view

    /** True while a drag turns or pans the view. */
    val viewDragging: StateFlow<Boolean> = indoor.dragging

    /** A window edit the plan refused, to say why (F13). */
    val refused: StateFlow<Rejection?> = indoor.refused

    fun mapTransform(view: MapView): MapTransform = indoor.mapTransform(view)

    val mapActions =
        MapActions(
            onTap = indoor::mapTap,
            onDragStart = indoor::mapDragStart,
            onDrag = indoor::dragBy,
            onDragEnd = indoor::dragEnd,
            onZoomIn = { indoor.zoom(1) },
            onZoomOut = { indoor.zoom(-1) },
            onFit = indoor::reset,
            onNorthUp = indoor::north,
            onDrawn = onMapDrawn,
        )

    val previewActions =
        PreviewActions(
            onZoomIn = { indoor.zoom(1) },
            onZoomOut = { indoor.zoom(-1) },
            onTurnLeft = { indoor.turn(-1) },
            onTurnRight = { indoor.turn(1) },
            onReset = indoor::reset,
            onNorth = indoor::north,
        )

    /** The preview's transform for [view], at a [zoom] between levels while a change animates, on the window's [surfaceZ]. */
    fun diorama(view: MapView, zoom: Double, surfaceZ: Double?): DioramaTransform = indoor.diorama(view, zoom, surfaceZ)

    /** The lawn's radius that keeps it inside the main area at the fit. */
    fun maxLawnRadiusM(): Double = indoor.maxLawnRadiusM()

    fun lawnRadiusFactor(): Double = indoor.lawnRadiusFactor()

    /** The view's target in plan meters, the fit's center for a plan never viewed. */
    fun viewTarget(view: MapView): Vec2 = indoor.target(view)

    /** A pinch on the preview: [hit] is the plan point under it, [uid] the item it landed on. */
    fun onPreviewTap(hit: Vec2?, uid: String?, onEntity: Boolean) {
        when {
            uid != null -> indoor.tap(hit ?: state.value.plan.item(uid)?.position ?: Vec2.ZERO, ViewTarget.ITEM, uid)
            hit != null && onEntity -> indoor.tap(hit, ViewTarget.GROUND, null)
            else -> indoor.tapNone()
        }
    }

    fun onViewDragStart(uid: String?) = indoor.dragStart(uid)

    fun onViewDrag(dxDp: Double, dyDp: Double) = indoor.dragBy(dxDp, dyDp)

    fun onViewDragEnd(cancelled: Boolean) = indoor.dragEnd(cancelled)

    /** The sun's time zone offset, for the Plot pane's D-42 note. */
    fun zoneOffsetSeconds(): Int = sun.zoneOffsetSeconds()

    /** The Summary pane should bring the warnings into view, once (UI-14). */
    val warningsAsked: StateFlow<Boolean> = warningsRequest.asStateFlow()

    /** A boundary edit the Plot pane's fields couldn't make, to say why (F13). */
    val plotError: StateFlow<Rejection?> = _plotError.asStateFlow()

    val libraryState: StateFlow<LibraryUiState> =
        combine(panes.pane, settings.state, library.index, saver.saveFailed, ::LibraryUiState)
            .stateIn(
                scope,
                SharingStarted.Eagerly,
                LibraryUiState(panes.pane.value, settings.state.value, library.index.value, saver.saveFailed.value),
            )

    /** The header's selected button: the pane on screen, which the Item pane covers (UI-02). */
    fun shownPane(itemShown: Boolean): InspectorPane = panes.shown(itemShown)

    val addActions =
        AddActions(
            onBack = panes::backToSummary,
            onArm = indoor::arm,
            onPlaceCenter = indoor::placeCenter,
            onKeepPlacing = indoor::setKeepPlacing,
            onCancel = indoor::cancel,
        )

    val itemActions =
        ItemActions(
            onBack = ::onItemBack,
            onClose = ::onCloseItem,
            onBuy = ::onBuy,
            onRotate = { indoor.edit(EditorIntent.Rotate(it)) },
            onDuplicate = { indoor.edit(EditorIntent.Duplicate) },
            onDelete = { indoor.edit(EditorIntent.Delete) },
            onNudge = indoor::nudge,
        )

    val plansActions =
        PlansActions(
            onBack = panes::backToSummary,
            onRename = library::rename,
            onNew = library::create,
            onDuplicate = library::duplicate,
            onDelete = library::delete,
            onOpen = library::open,
            onSaveSnapshot = { snapshots.save() },
            onRestoreSnapshot = snapshots::restore,
            onDeleteSnapshot = snapshots::delete,
            onExport = { export.export() },
            onIncludeLocation = export::setIncludeLocation,
            onImportPlan = planImports::start,
        )

    /** An imported boundary waiting in the main area, and why the last import failed (FR-36, FR-37). */
    val boundaryPreview: StateFlow<BoundaryPreview?> = boundaryImport.preview

    val boundaryImportFailed: StateFlow<ImportError?> = boundaryImport.failed

    val planImportFailed: StateFlow<Boolean> = planImports.failed

    /** Import shows only with a picker: DBG `picker fake`, or the system's once its probe found it (OQ-03). */
    fun canImport(): Boolean = planImports.available()

    fun onApplyImport() = boundaryImport.apply()

    fun onCancelImport() = boundaryImport.cancel()

    fun onImportFailureShown() {
        boundaryImport.onFailureShown()
        planImports.onFailureShown()
    }

    /** Export's switch, whether it's running, and how the last one ended (FR-36). */
    val includeLocation: StateFlow<Boolean> = export.includeLocation

    val exporting: StateFlow<Boolean> = export.running

    val exportOutcome: StateFlow<ExportOutcome?> = export.outcome

    fun canExport(): Boolean = export.available()

    fun onExportOutcomeShown() = export.onOutcomeShown()

    /** The other plans' tiles (DATA-04). */
    val planThumbImages: StateFlow<Map<String, ImageBitmap>> = planThumbs.images

    fun loadPlanThumbs(index: PlanIndex) = planThumbs.load(index)

    /** The open plan's snapshots, newest first (FR-35). */
    val snapshotList: StateFlow<List<Snapshot>> = snapshots.list

    fun hasDefaultName(snapshot: Snapshot): Boolean = snapshots.hasDefaultName(snapshot)

    val plotActions =
        PlotActions(
            onBack = panes::backToSummary,
            onRect = { w, d -> applyPlot(PlanAction.SetRect(w, d)) },
            onClear = { applyPlot(PlanAction.ClearBoundary) },
            onEdgeLength = { edge, length -> applyPlot(PlanAction.SetEdgeLength(edge, length)) },
            onLocation = { applyPlot(PlanAction.SetLocation(it)) },
            onNorth = { applyPlot(PlanAction.SetNorth(it, NorthSource.TYPED)) },
            onImportBoundary = boundaryImport::start,
        )

    val settingsActions =
        SettingsActions(
            onBack = panes::backToSummary,
            onLanguage = languages::choose,
            onBreakMinutes = settings::setBreakMinutes,
            onDockFollow = settings::setDockFollow,
            onFadeWalking = settings::setFadeWalking,
            onGardenVolume = settings::setGardenVolume,
            onShowLabels = settings::setShowLabels,
            onSnapOn = settings::setSnapOn,
            onReduceMotion = settings::setReduceMotion,
            onUnits = settings::setUnits,
            onGridStep = settings::setGridStep,
            onLabelScale = settings::setLabelScale,
            onRegion = settings::setRegion,
            onTakeTour = ::onTakeTour,
            onControls = tours::showControls,
            onGardenTour = tours::setGardenTourDue,
        )

    /** Settings → Help → "Take the tour": the window tour from its first card, over the Summary pane. */
    private fun onTakeTour() {
        panes.backToSummary()
        tours.start(TourId.WINDOW)
    }

    val state: StateFlow<PlannerUiState> =
        combine(session.state, plans.state, catalogs.state, links.failedUrl, rules.state, ::uiState)
            .stateIn(
                scope,
                SharingStarted.Eagerly,
                uiState(session.state.value, plans.state.value, catalogs.state.value, links.failedUrl.value, rules.state.value),
            )

    fun onGoToGarden(source: OpenSource) = session.goToGarden(source)

    /** The name button always opens Plans. */
    fun onOpenPlans() = panes.show(InspectorPane.PLANS)

    /** The plot chip opens the Plot pane (UI-02). */
    fun onOpenPlot() = panes.show(InspectorPane.PLOT)

    /** The footer's warnings chip: the Summary pane, which scrolls to them (UI-14). */
    fun onShowWarnings() {
        panes.show(InspectorPane.SUMMARY)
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

    /** A header button opens its pane, or closes it if it's the one on screen (UI-02). */
    fun onToggleAdd() = panes.toggle(InspectorPane.ADD)

    fun onToggleShopping() = panes.toggle(InspectorPane.SHOPPING)

    fun onTogglePlans() = panes.toggle(InspectorPane.PLANS)

    fun onToggleSettings() = panes.toggle(InspectorPane.SETTINGS)

    fun onBackToSummary() = panes.backToSummary()

    /** A Shopping row's button: the type's first Amazon search (FR-38). */
    fun onOpenTypeLink(type: CatalogItem) = links.open(type, 0)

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

    /** A row selects the item here and in the garden, which read the same plan session, and focuses the preview on it (UI-04, D-48). */
    fun onSelect(uid: String) {
        panes.showItem()
        indoor.select(uid)
    }

    /** The Item pane's close deselects, which shows the pane under it: Summary, Add or Shopping (UI-05). */
    fun onCloseItem() {
        coordinator.edit(EditorIntent.Deselect(DeselectReason.CANCEL), canEdit = true, user = null)
    }

    /** The Item pane's back returns to Summary (UI-01). */
    private fun onItemBack() {
        panes.backToSummary()
        onCloseItem()
    }

    fun onRefusedShown() = indoor.onRefusedShown()

    /**
     * A key no field or button used (§5.5, when `KEY_EVENTS`): arrows nudge relative to the view, R and Shift+R rotate, Ctrl+D
     * duplicates, Delete or Backspace deletes, Ctrl+Z and Ctrl+Shift+Z undo and redo, Esc cancels. True when it did something.
     */
    fun onKey(keyCode: Int, ctrl: Boolean, shift: Boolean): Boolean {
        if (!PlatformConfig.KEY_EVENTS) return false
        val shortcut = WindowKeys.shortcut(keyCode, ctrl, shift) ?: return false
        val editor = state.value.editor
        when (shortcut) {
            WindowShortcut.UNDO -> onUndo()
            WindowShortcut.REDO -> onRedo()
            WindowShortcut.CANCEL -> {
                if (editor.mode == EditorMode.Idle && !editor.hasSelection) return false
                indoor.cancel()
            }
            else -> {
                if (editor.selectedUid == null) return false
                when (shortcut) {
                    WindowShortcut.NUDGE_FORWARD -> indoor.nudge(NudgeDir.FORWARD)
                    WindowShortcut.NUDGE_BACK -> indoor.nudge(NudgeDir.BACK)
                    WindowShortcut.NUDGE_LEFT -> indoor.nudge(NudgeDir.LEFT)
                    WindowShortcut.NUDGE_RIGHT -> indoor.nudge(NudgeDir.RIGHT)
                    WindowShortcut.ROTATE_CW -> indoor.edit(EditorIntent.Rotate(EditorConfig.ROTATE_SMALL_DEG))
                    WindowShortcut.ROTATE_CCW -> indoor.edit(EditorIntent.Rotate(-EditorConfig.ROTATE_SMALL_DEG))
                    WindowShortcut.DUPLICATE -> indoor.edit(EditorIntent.Duplicate)
                    WindowShortcut.DELETE -> indoor.edit(EditorIntent.Delete)
                    else -> return false
                }
            }
        }
        return true
    }

    fun onClearItems() = coordinator.clearItems()

    fun onBuy(index: Int) = session.buyFromWindow(index)

    fun onLinkCopied() = links.onLinkCopied()

    fun onFailureClosed() = links.dismissFailure()

    private fun uiState(garden: GardenState, plan: SessionState, catalog: CatalogState, failedUrl: String?, rules: RulesState) =
        PlannerUiState(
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
