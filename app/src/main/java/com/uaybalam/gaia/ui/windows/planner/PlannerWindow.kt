package com.uaybalam.gaia.ui.windows.planner

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Process
import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.windows.LocalSnackbarHostState
import com.pico.spatial.ui.design.windows.SnackbarDuration
import com.pico.spatial.ui.design.windows.SnackbarResult
import com.uaybalam.gaia.R
import com.uaybalam.gaia.config.UiConfig
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.core.config.PlacementConfig
import com.uaybalam.gaia.core.config.SafetyConfig
import com.uaybalam.gaia.core.editor.EditorMode
import com.uaybalam.gaia.core.money.MoneyFormat
import com.uaybalam.gaia.core.importing.ImportError
import com.uaybalam.gaia.core.plan.Rejection
import com.uaybalam.gaia.core.plan.Snapshot
import com.uaybalam.gaia.core.tour.TourId
import com.uaybalam.gaia.core.tour.TourTarget
import com.uaybalam.gaia.domain.ExportOutcome
import com.uaybalam.gaia.domain.InspectorPane
import com.uaybalam.gaia.log.GaiaLog
import com.uaybalam.gaia.platform.ContainerIds
import com.uaybalam.gaia.platform.LocalAppContainer
import com.uaybalam.gaia.ui.common.ConsumeBack
import com.uaybalam.gaia.ui.common.ContainerLifecycle
import com.uaybalam.gaia.ui.common.plotChipText
import com.uaybalam.gaia.ui.theme.GaiaType
import com.uaybalam.gaia.ui.tour.ControlsDialog
import com.uaybalam.gaia.ui.tour.LocalTourTargets
import com.uaybalam.gaia.ui.tour.TourMetrics
import com.uaybalam.gaia.ui.tour.TourOverlay
import com.uaybalam.gaia.ui.tour.TourTargets
import com.uaybalam.gaia.ui.tour.tourTarget
import com.uaybalam.gaia.ui.windows.planner.dialogs.BrowserFailureDialog
import com.uaybalam.gaia.ui.windows.planner.dialogs.OutdoorChecklistDialog
import com.uaybalam.gaia.ui.windows.planner.inspector.AddPane
import com.uaybalam.gaia.ui.windows.planner.inspector.ItemPane
import com.uaybalam.gaia.ui.windows.planner.inspector.PlanFilesState
import com.uaybalam.gaia.ui.windows.planner.inspector.PlansPane
import com.uaybalam.gaia.ui.windows.planner.inspector.PlotPane
import com.uaybalam.gaia.ui.windows.planner.inspector.SettingsPane
import com.uaybalam.gaia.ui.windows.planner.inspector.ShoppingPane
import com.uaybalam.gaia.ui.windows.planner.inspector.SummaryPane

/**
 * PlannerWindow (UI-01): the header, the 3D preview or the 2D map in the main area, the Inspector's panes and the footer, plus the
 * outdoor checklist, the browser failure dialog and the window's messages. With `KEY_EVENTS`, §5.5's shortcuts act on the
 * selection when no field or button used the key. The window's surface is PicoTheme's glass (the manifest's material
 * background), so nothing paints the root.
 */
@Composable
fun PlannerWindow(modifier: Modifier = Modifier) {
    val app = LocalAppContainer.current
    val scope = rememberCoroutineScope()
    val viewModel =
        remember {
            PlannerViewModel(
                app.gardenSession,
                app.planSession,
                app.sessionCoordinator,
                app.autoSaver,
                app.planLibrary,
                app.settings,
                app.linkCoordinator,
                app.catalogRepository,
                app.planRules,
                app.thumbnails,
                app.sunSession,
                app.snapshots,
                app.planExport,
                app.planImports,
                app.boundaryImport,
                app.planThumbnails,
                app.indoorView,
                app.indoorDisplay,
                app.debugHooks::onMapDrawn,
                app.inspectorPanes,
                app.warningsAsked,
                app.tours,
                scope,
            )
        }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val library by viewModel.libraryState.collectAsStateWithLifecycle()
    val plotError by viewModel.plotError.collectAsStateWithLifecycle()
    val warningsAsked by viewModel.warningsAsked.collectAsStateWithLifecycle()
    val thumbs by viewModel.thumbs.collectAsStateWithLifecycle()
    val refused by viewModel.refused.collectAsStateWithLifecycle()
    val snapshots by viewModel.snapshotList.collectAsStateWithLifecycle()
    val planThumbs by viewModel.planThumbImages.collectAsStateWithLifecycle()
    val includeLocation by viewModel.includeLocation.collectAsStateWithLifecycle()
    val exporting by viewModel.exporting.collectAsStateWithLifecycle()
    val exportOutcome by viewModel.exportOutcome.collectAsStateWithLifecycle()
    val boundaryFailed by viewModel.boundaryImportFailed.collectAsStateWithLifecycle()
    val planImportFailed by viewModel.planImportFailed.collectAsStateWithLifecycle()
    val inVolume by viewModel.inVolume.collectAsStateWithLifecycle()
    val importing by viewModel.boundaryPreview.collectAsStateWithLifecycle()
    val controlsShown by app.tours.controlsShown.collectAsStateWithLifecycle()
    val tour by app.tours.state.collectAsStateWithLifecycle()
    val tourContext by app.tours.context.collectAsStateWithLifecycle()
    val tourTargets = remember { TourTargets() }
    val clipboard = LocalClipboardManager.current
    var linksCopied by remember { mutableIntStateOf(0) }
    val focus = remember { FocusRequester() }

    // B and Y arrive as Back on PICO OS 6: Back closes an open pane, and never the window.
    ConsumeBack(ContainerIds.PLANNER) {
        if (app.inspectorPanes.pane.value != InspectorPane.SUMMARY) app.inspectorPanes.backToSummary()
    }
    // Narrowing or widening the window relaunches its Activity (a configuration change): that isn't the window closing.
    val activity = LocalContext.current.findActivity()
    ContainerLifecycle(
        container = ContainerIds.PLANNER,
        onShown = app.gardenVolume::onPlannerShown,
        onGone = { if (activity?.isChangingConfigurations != true) app.gardenVolume.onPlannerGone() },
        onForeground = viewModel::onPlannerForeground,
        onBackground = viewModel::onPlannerBackground,
    )
    LaunchedEffect(Unit) {
        LaunchReport.once()
        focus.requestFocus()
        app.tours.onWindowShown()
    }

    // The window takes focus so a keyboard's keys reach it (§5.5). The probe sees every key first; the shortcuts get only what a
    // focused text field or button didn't use. The window tour's overlay sits over everything, above the main area's portal.
    CompositionLocalProvider(LocalTourTargets provides tourTargets) {
        Box(modifier.fillMaxSize()) {
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .onPreviewKeyEvent { event ->
                            if (event.type == KeyEventType.KeyDown) {
                                app.debugHooks.onWindowKey(event.nativeKeyEvent.keyCode, event.isCtrlPressed, event.isShiftPressed)
                            }
                            false
                        }
                        .onKeyEvent { event ->
                            event.type == KeyEventType.KeyDown &&
                                viewModel.onKey(event.nativeKeyEvent.keyCode, event.isCtrlPressed, event.isShiftPressed)
                        }
                        .focusRequester(focus)
                        .focusable()
                        .padding(UiConfig.WINDOW_PADDING)
            ) {
                val plotChip = plotChipText(state.plan.plot, state.plan.units)
                val pane = viewModel.shownPane(itemShown(state))
                val files = PlanFilesState(viewModel.canExport(), viewModel.canImport(), includeLocation, exporting)
                if (inVolume) {
                    // Beside the Garden volume (the mockup "PlannerWindow + Garden volume"): no main area, the Inspector at full width.
                    CompactHeader(
                        planName = state.plan.name,
                        plotChip = plotChip,
                        canUndo = state.canUndo,
                        canRedo = state.canRedo,
                        pane = pane,
                        onUndo = viewModel::onUndo,
                        onRedo = viewModel::onRedo,
                        onOpenPlans = viewModel::onOpenPlans,
                        onOpenPlot = viewModel::onOpenPlot,
                        onToggleAdd = viewModel::onToggleAdd,
                        onToggleShopping = viewModel::onToggleShopping,
                        onTogglePlans = viewModel::onTogglePlans,
                        onToggleSettings = viewModel::onToggleSettings,
                        onGoToGarden = viewModel::onGoToGarden,
                    )
                    Spacer(Modifier.height(UiConfig.SECTION_GAP))
                    Box(Modifier.fillMaxWidth().height(UiConfig.NARROW_BODY_HEIGHT)) {
                        Inspector(state, library, thumbs, planThumbs, snapshots, files, viewModel, warningsAsked, Modifier.fillMaxSize().tourTarget(TourTarget.INSPECTOR))
                        // An imported boundary's card (FR-37) at the body's bottom; its outline shows on the volume's slab.
                        importing?.let { preview ->
                            ImportCard(
                                preview = preview,
                                units = state.plan.units,
                                onApply = viewModel::onApplyImport,
                                onCancel = viewModel::onCancelImport,
                                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = UiConfig.MAIN_INSET),
                            )
                        }
                    }
                } else {
                    Header(
                        planName = state.plan.name,
                        plotChip = plotChip,
                        canUndo = state.canUndo,
                        canRedo = state.canRedo,
                        pane = pane,
                        onUndo = viewModel::onUndo,
                        onRedo = viewModel::onRedo,
                        onOpenPlans = viewModel::onOpenPlans,
                        onOpenPlot = viewModel::onOpenPlot,
                        onToggleAdd = viewModel::onToggleAdd,
                        onToggleShopping = viewModel::onToggleShopping,
                        onTogglePlans = viewModel::onTogglePlans,
                        onToggleSettings = viewModel::onToggleSettings,
                        onGoToGarden = viewModel::onGoToGarden,
                    )
                    Spacer(Modifier.height(UiConfig.SECTION_GAP))
                    Row(Modifier.fillMaxWidth().height(UiConfig.BODY_HEIGHT)) {
                        val mainArea = Modifier.width(UiConfig.MAIN_WIDTH).fillMaxHeight().tourTarget(TourTarget.MAIN_AREA)
                        if (app.debugHooks.plannerProbeShowing()) {
                            app.debugHooks.PlannerProbe(mainArea)
                        } else {
                            MainArea(state, viewModel, mainArea)
                        }
                        Spacer(Modifier.width(UiConfig.BODY_GAP))
                        Inspector(
                            state,
                            library,
                            thumbs,
                            planThumbs,
                            snapshots,
                            files,
                            viewModel,
                            warningsAsked,
                            Modifier.width(UiConfig.INSPECTOR_WIDTH).fillMaxHeight().tourTarget(TourTarget.INSPECTOR),
                        )
                    }
                }
                Spacer(Modifier.height(UiConfig.SECTION_GAP))
                Footer(
                    total = MoneyFormat.format(state.totals.total, state.plan.region),
                    count = state.totals.count,
                    warnings = state.rules.result.warnings,
                    onWarnings = viewModel::onShowWarnings,
                    modifier = Modifier.tourTarget(TourTarget.FOOTER),
                )
            }
            tour?.takeIf { it.tour == TourId.WINDOW }?.let { running ->
                TourOverlay(
                    state = running,
                    context = tourContext,
                    targets = tourTargets,
                    metrics = TourMetrics.WINDOW,
                    onNext = app.tours::next,
                    onBack = app.tours::back,
                    onSkip = app.tours::skip,
                    onPractice = app.tours::practice,
                    modifier = Modifier.matchParentSize(),
                )
            }
        }
    }

    if (controlsShown) {
        ControlsDialog(onClose = app.tours::closeControls)
    }
    if (state.checklistVisible) {
        OutdoorChecklistDialog(onReady = viewModel::onChecklistReady, onNotNow = viewModel::onChecklistNotNow)
    }
    state.failedUrl?.let { url ->
        BrowserFailureDialog(
            onCopy = {
                clipboard.setText(AnnotatedString(url))
                viewModel.onLinkCopied()
                linksCopied++
            },
            onClose = viewModel::onFailureClosed,
        )
    }
    val importError = boundaryFailed ?: ImportError.UNREADABLE.takeIf { planImportFailed }
    WindowMessages(state, library.saveFailed, plotError, refused, exportOutcome, importError, viewModel, linksCopied)
}

private tailrec fun Context.findActivity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

/** True while the Inspector shows the Item pane's item. */
private fun itemShown(state: PlannerUiState): Boolean {
    val item = state.editor.selectedUid?.let(state.plan::item) ?: return false
    return state.catalog?.get(item.typeId) != null
}

/**
 * The Inspector column (UI-01): Plot, Plans or Settings when opened; else the Item pane while an item is selected; else Add or
 * Shopping when opened, otherwise Summary.
 */
@Composable
private fun Inspector(
    state: PlannerUiState,
    library: LibraryUiState,
    thumbs: Map<String, ImageBitmap>,
    planThumbs: Map<String, ImageBitmap>,
    snapshots: List<Snapshot>,
    files: PlanFilesState,
    viewModel: PlannerViewModel,
    warningsAsked: Boolean,
    modifier: Modifier = Modifier,
) {
    val item = state.editor.selectedUid?.let(state.plan::item)
    val type = item?.let { state.catalog?.get(it.typeId) }
    val catalog = state.catalog
    Box(
        modifier =
            modifier
                .clip(RoundedCornerShape(UiConfig.INSPECTOR_CORNER))
                .background(VisualConfig.inspectorFill)
                .padding(UiConfig.INSPECTOR_PADDING),
    ) {
        when {
            library.pane == InspectorPane.PLOT -> PlotPane(state.plan, viewModel.zoneOffsetSeconds(), files.canImport, viewModel.plotActions)
            library.pane == InspectorPane.PLANS -> {
                LaunchedEffect(library.index) { viewModel.loadPlanThumbs(library.index) }
                PlansPane(state.plan, library.index, state.catalog, planThumbs, snapshots, viewModel::hasDefaultName, files, viewModel.plansActions)
            }
            library.pane == InspectorPane.SETTINGS -> SettingsPane(library.settings, viewModel.settingsActions)
            item != null && type != null && catalog != null ->
                ItemPane(item, type, thumbs[type.id], state.plan, catalog, state.rules, viewModel.itemActions)
            library.pane == InspectorPane.ADD ->
                AddPane(
                    catalog = catalog,
                    region = state.plan.region,
                    armedType = (state.editor.mode as? EditorMode.Armed)?.typeId,
                    keepPlacing = state.editor.keepPlacing,
                    atLimit = state.plan.items.size >= PlacementConfig.MAX_ITEMS,
                    thumbs = thumbs,
                    actions = viewModel.addActions,
                )
            library.pane == InspectorPane.SHOPPING ->
                ShoppingPane(state.plan, catalog, thumbs, viewModel::onBackToSummary, viewModel::onOpenTypeLink)
            else ->
                SummaryPane(
                    plan = state.plan,
                    totals = state.totals,
                    catalog = catalog,
                    rules = state.rules.result,
                    loading = state.catalogLoading,
                    scrollToWarnings = warningsAsked,
                    onWarningsShown = viewModel::onWarningsShown,
                    onSelect = viewModel::onSelect,
                    onClearItems = viewModel::onClearItems,
                    onGoToGarden = viewModel::onGoToGarden,
                )
        }
    }
}

/**
 * The window's one-line messages (SP-13): the exit reminder after every Stage close, a failed open, a failed save, a refused boundary
 * edit and an item past the 200-item limit.
 */
@Composable
private fun WindowMessages(
    state: PlannerUiState,
    saveFailed: Boolean,
    plotError: Rejection?,
    refused: Rejection?,
    exportOutcome: ExportOutcome?,
    importError: ImportError?,
    viewModel: PlannerViewModel,
    linksCopied: Int,
) {
    val snack = LocalSnackbarHostState.current
    val exitReminder = stringResource(R.string.exit_reminder)
    val stageFailed = stringResource(R.string.stage_failed)
    val tryAgain = stringResource(R.string.try_again)
    val linkCopied = stringResource(R.string.snack_link_copied)
    val saveFailedText = stringResource(R.string.save_failed)
    val plotErrorText = plotError?.let { boundaryErrorText(it) }?.let { stringResource(it) }
    val maxItems = stringResource(R.string.notice_max_items)
    val importText = importError?.let { stringResource(importErrorText(it)) }
    val exportText =
        when (exportOutcome) {
            is ExportOutcome.Saved -> stringResource(R.string.export_done, exportOutcome.folders.joinToString(FOLDER_JOIN))
            ExportOutcome.Failed -> stringResource(R.string.export_failed)
            null -> null
        }
    val sun = painterResource(R.drawable.ic_gaia_sun)
    // Each flag is cleared after its snack ends: clearing it changes the effect's key, which would cancel the snack.
    LaunchedEffect(state.exitReminderPending) {
        if (!state.exitReminderPending) return@LaunchedEffect
        try {
            snack.show(
                message = {
                    Text(text = exitReminder, color = VisualConfig.white, style = GaiaType.body, fontWeight = FontWeight.Bold)
                },
                leadingIcon = {
                    Icon(
                        painter = sun,
                        contentDescription = null,
                        tint = VisualConfig.checklistAmber,
                        modifier = Modifier.size(UiConfig.SNACK_ICON),
                    )
                },
                duration = SnackbarDuration.custom(SafetyConfig.EXIT_SNACK_MS),
                enableBackgroundMaterial = false,
                backgroundColor = VisualConfig.snackFill,
            )
        } finally {
            viewModel.onExitReminderShown()
        }
    }
    LaunchedEffect(state.openFailed) {
        if (!state.openFailed) return@LaunchedEffect
        val result =
            try {
                snack.show(message = stageFailed, action = tryAgain)
            } finally {
                viewModel.onOpenFailureShown()
            }
        if (result == SnackbarResult.ActionPerformed) viewModel.onTryAgain()
    }
    LaunchedEffect(linksCopied) {
        if (linksCopied > 0) snack.show(message = linkCopied)
    }
    LaunchedEffect(plotErrorText) {
        if (plotErrorText == null) return@LaunchedEffect
        try {
            snack.show(message = plotErrorText)
        } finally {
            viewModel.onPlotErrorShown()
        }
    }
    LaunchedEffect(saveFailed) {
        if (!saveFailed) return@LaunchedEffect
        try {
            snack.show(message = saveFailedText)
        } finally {
            viewModel.onSaveFailureShown()
        }
    }
    LaunchedEffect(importText) {
        if (importText == null) return@LaunchedEffect
        try {
            snack.show(message = importText)
        } finally {
            viewModel.onImportFailureShown()
        }
    }
    LaunchedEffect(exportText) {
        if (exportText == null) return@LaunchedEffect
        try {
            snack.show(message = exportText)
        } finally {
            viewModel.onExportOutcomeShown()
        }
    }
    LaunchedEffect(refused) {
        if (refused != Rejection.MAX_ITEMS) return@LaunchedEffect
        try {
            snack.show(message = maxItems)
        } finally {
            viewModel.onRefusedShown()
        }
    }
}

private const val FOLDER_JOIN = " · "

/** An import's failure in F13's words. */
private fun importErrorText(error: ImportError): Int =
    when (error) {
        ImportError.NO_POLYGON -> R.string.imp_none
        ImportError.SELF_INTERSECTS -> R.string.imp_cross
        ImportError.TOO_LARGE -> R.string.imp_large
        ImportError.TOO_SMALL -> R.string.imp_small
        ImportError.UNREADABLE -> R.string.imp_unreadable
    }

/** A refused boundary edit's words (F13). */
private fun boundaryErrorText(rejection: Rejection): Int? =
    when (rejection) {
        Rejection.BOUNDARY_SELF_INTERSECTS -> R.string.err_cross
        Rejection.BOUNDARY_TOO_SMALL -> R.string.err_small
        Rejection.BOUNDARY_TOO_LARGE -> R.string.err_large
        Rejection.BOUNDARY_TOO_FEW -> R.string.err_few
        Rejection.BOUNDARY_TOO_MANY -> R.string.err_many
        else -> null
    }

/** Reports the cold start once per process (PERF-01). */
private object LaunchReport {
    private var reported = false

    fun once() {
        if (reported) return
        reported = true
        GaiaLog.evt("launch_window_shown", "elapsed_ms" to SystemClock.elapsedRealtime() - Process.getStartElapsedRealtime())
    }
}
