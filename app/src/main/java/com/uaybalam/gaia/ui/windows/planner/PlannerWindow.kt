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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.windows.LocalSnackbarHostState
import com.pico.spatial.ui.design.windows.SnackbarDuration
import com.pico.spatial.ui.design.windows.SnackbarResult
import com.uaybalam.gaia.R
import com.uaybalam.gaia.config.UiConfig
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.core.config.SafetyConfig
import com.uaybalam.gaia.log.GaiaLog
import com.uaybalam.gaia.platform.ContainerIds
import com.uaybalam.gaia.platform.LocalAppContainer
import com.uaybalam.gaia.ui.common.ContainerLifecycle
import com.uaybalam.gaia.ui.theme.GaiaType
import com.uaybalam.gaia.ui.windows.planner.dialogs.OutdoorChecklistDialog

/**
 * PlannerWindow (UI-01), Phase 1's static layout: the header, the Garden card in the main area, the Summary placeholder
 * in the Inspector and the footer, plus the outdoor checklist and the exit reminder. The window's surface is PicoTheme's
 * glass (the manifest's material background), so nothing paints the root.
 */
@Composable
fun PlannerWindow(modifier: Modifier = Modifier) {
    val app = LocalAppContainer.current
    val scope = rememberCoroutineScope()
    val viewModel = remember { PlannerViewModel(app.gardenSession, scope) }
    val state by viewModel.state.collectAsStateWithLifecycle()

    ContainerLifecycle(container = ContainerIds.PLANNER)
    LaunchedEffect(Unit) { LaunchReport.once() }

    Column(modifier = modifier.fillMaxSize().padding(UiConfig.WINDOW_PADDING)) {
        Header(onGoToGarden = viewModel::onGoToGarden)
        Spacer(Modifier.height(UiConfig.SECTION_GAP))
        Row(Modifier.fillMaxWidth().height(UiConfig.BODY_HEIGHT)) {
            val mainArea = Modifier.width(UiConfig.MAIN_WIDTH).fillMaxHeight()
            if (app.debugHooks.plannerProbeShowing()) {
                app.debugHooks.PlannerProbe(mainArea)
            } else {
                GardenCard(onGoToGarden = viewModel::onGoToGarden, modifier = mainArea)
            }
            Spacer(Modifier.width(UiConfig.BODY_GAP))
            SummaryPlaceholder(Modifier.width(UiConfig.INSPECTOR_WIDTH).fillMaxHeight())
        }
        Spacer(Modifier.height(UiConfig.SECTION_GAP))
        Footer()
    }

    if (state.checklistVisible) {
        OutdoorChecklistDialog(onReady = viewModel::onChecklistReady, onNotNow = viewModel::onChecklistNotNow)
    }
    WindowMessages(state, viewModel)
}

/** The Inspector's Summary pane until Phase 2 fills it (F1). */
@Composable
private fun SummaryPlaceholder(modifier: Modifier = Modifier) {
    Box(
        modifier =
            modifier
                .clip(RoundedCornerShape(UiConfig.INSPECTOR_CORNER))
                .background(VisualConfig.inspectorFill)
                .padding(UiConfig.INSPECTOR_PADDING),
    ) {
        Text(
            text = stringResource(R.string.empty_plan),
            color = PicoTheme.colorScheme.labelPrimary,
            style = GaiaType.body,
        )
    }
}

/** The window's one-line messages (SP-13): the exit reminder after every Stage close, and a failed open. */
@Composable
private fun WindowMessages(state: PlannerUiState, viewModel: PlannerViewModel) {
    val snack = LocalSnackbarHostState.current
    val exitReminder = stringResource(R.string.exit_reminder)
    val stageFailed = stringResource(R.string.stage_failed)
    val tryAgain = stringResource(R.string.try_again)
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
