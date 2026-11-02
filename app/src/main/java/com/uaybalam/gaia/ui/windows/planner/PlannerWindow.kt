package com.uaybalam.gaia.ui.windows.planner

import android.os.Process
import android.os.SystemClock
import androidx.compose.foundation.background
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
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
import com.uaybalam.gaia.core.config.SafetyConfig
import com.uaybalam.gaia.core.money.MoneyFormat
import com.uaybalam.gaia.core.plan.Rejection
import com.uaybalam.gaia.log.GaiaLog
import com.uaybalam.gaia.platform.ContainerIds
import com.uaybalam.gaia.platform.LocalAppContainer
import com.uaybalam.gaia.ui.common.ContainerLifecycle
import com.uaybalam.gaia.ui.common.plotChipText
import com.uaybalam.gaia.ui.theme.GaiaType
import com.uaybalam.gaia.ui.windows.planner.dialogs.BrowserFailureDialog
import com.uaybalam.gaia.ui.windows.planner.dialogs.OutdoorChecklistDialog
import com.uaybalam.gaia.ui.windows.planner.inspector.ItemPane
import com.uaybalam.gaia.ui.windows.planner.inspector.PlansPane
import com.uaybalam.gaia.ui.windows.planner.inspector.PlotPane
import com.uaybalam.gaia.ui.windows.planner.inspector.SettingsPane
import com.uaybalam.gaia.ui.windows.planner.inspector.SummaryPane

/**
 * PlannerWindow (UI-01): the header, the Garden card in the main area, the Summary or Item pane in the Inspector and the
 * footer, plus the outdoor checklist, the browser failure dialog and the exit reminder. The window's surface is PicoTheme's
 * glass (the manifest's material background), so nothing paints the root.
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
                app.inspectorPane,
                app.warningsAsked,
                scope,
            )
        }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val library by viewModel.libraryState.collectAsStateWithLifecycle()
    val plotError by viewModel.plotError.collectAsStateWithLifecycle()
    val warningsAsked by viewModel.warningsAsked.collectAsStateWithLifecycle()
    val thumbs by viewModel.thumbs.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    var linksCopied by remember { mutableIntStateOf(0) }

    ContainerLifecycle(
        container = ContainerIds.PLANNER,
        onForeground = viewModel::onPlannerForeground,
        onBackground = viewModel::onPlannerBackground,
    )
    LaunchedEffect(Unit) { LaunchReport.once() }

    Column(modifier = modifier.fillMaxSize().padding(UiConfig.WINDOW_PADDING)) {
        Header(
            planName = state.plan.name,
            plotChip = plotChipText(state.plan.plot, state.plan.units),
            canUndo = state.canUndo,
            canRedo = state.canRedo,
            pane = library.pane,
            onUndo = viewModel::onUndo,
            onRedo = viewModel::onRedo,
            onOpenPlans = viewModel::onOpenPlans,
            onOpenPlot = viewModel::onOpenPlot,
            onTogglePlans = viewModel::onTogglePlans,
            onToggleSettings = viewModel::onToggleSettings,
            onGoToGarden = viewModel::onGoToGarden,
        )
        Spacer(Modifier.height(UiConfig.SECTION_GAP))
        Row(Modifier.fillMaxWidth().height(UiConfig.BODY_HEIGHT)) {
            val mainArea = Modifier.width(UiConfig.MAIN_WIDTH).fillMaxHeight()
            if (app.debugHooks.plannerProbeShowing()) {
                app.debugHooks.PlannerProbe(mainArea)
            } else {
                GardenCard(state.plan.site, state.plan.units, viewModel::onGoToGarden, mainArea)
            }
            Spacer(Modifier.width(UiConfig.BODY_GAP))
            Inspector(state, library, thumbs, viewModel, warningsAsked, Modifier.width(UiConfig.INSPECTOR_WIDTH).fillMaxHeight())
        }
        Spacer(Modifier.height(UiConfig.SECTION_GAP))
        Footer(
            total = MoneyFormat.format(state.totals.total, state.plan.region),
            count = state.totals.count,
            warnings = state.rules.result.warnings,
            onWarnings = viewModel::onShowWarnings,
        )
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
    WindowMessages(state, library.saveFailed, plotError, viewModel, linksCopied)
}

/** The Inspector column (UI-01): Plans or Settings when opened, the Item pane while an item is selected, otherwise Summary. */
@Composable
private fun Inspector(
    state: PlannerUiState,
    library: LibraryUiState,
    thumbs: Map<String, ImageBitmap>,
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
            library.pane == InspectorPane.PLOT -> PlotPane(state.plan, viewModel.zoneOffsetSeconds(), viewModel.plotActions)
            library.pane == InspectorPane.PLANS -> PlansPane(state.plan, library.index, state.catalog, viewModel.plansActions)
            library.pane == InspectorPane.SETTINGS -> SettingsPane(library.settings, viewModel.settingsActions)
            item != null && type != null && catalog != null ->
                ItemPane(item, type, thumbs[type.id], state.plan, catalog, state.rules, viewModel::onCloseItem, viewModel::onBuy)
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
                )
        }
    }
}

/** The window's one-line messages (SP-13): the exit reminder after every Stage close, a failed open and a failed save. */
@Composable
private fun WindowMessages(state: PlannerUiState, saveFailed: Boolean, plotError: Rejection?, viewModel: PlannerViewModel, linksCopied: Int) {
    val snack = LocalSnackbarHostState.current
    val exitReminder = stringResource(R.string.exit_reminder)
    val stageFailed = stringResource(R.string.stage_failed)
    val tryAgain = stringResource(R.string.try_again)
    val linkCopied = stringResource(R.string.snack_link_copied)
    val saveFailedText = stringResource(R.string.save_failed)
    val plotErrorText = plotError?.let { boundaryErrorText(it) }?.let { stringResource(it) }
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
