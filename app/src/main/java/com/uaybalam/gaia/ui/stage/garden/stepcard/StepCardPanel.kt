package com.uaybalam.gaia.ui.stage.garden.stepcard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.material.backgroundMaterial
import com.pico.spatial.ui.platform.Material
import com.uaybalam.gaia.R
import com.uaybalam.gaia.config.UiConfig
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.core.config.StepCardConfig
import com.uaybalam.gaia.core.garden.SetupProgress
import com.uaybalam.gaia.core.garden.SetupStepKind
import com.uaybalam.gaia.core.garden.SetupSteps
import com.uaybalam.gaia.ui.stage.garden.GardenViewModel
import com.uaybalam.gaia.ui.stage.garden.dock.AlignStepPanel
import com.uaybalam.gaia.ui.theme.GaiaType

/**
 * The step card (headset feedback, 2026-11-27: setting the markers was confusing, and the user got lost): the site set-up's steps
 * on a card in front of the user, which comes back in front when they turn or walk away from it (`StepCardFollow`), instead of on
 * the dock, which stays where it is. A progress row names every step and marks the current one; under it, the step itself with its
 * buttons. Laid out at the dock's scale; `StepCardPlacer` places and hides the panel.
 */
@Composable
fun StepCardPanel(viewModel: GardenViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    if (!state.showsAlignStep) return
    val progress = SetupSteps.of(state.align, state.plan) ?: return
    BoxWithConstraints(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val outer = LocalDensity.current
        val scale = maxWidth.value / StepCardConfig.W_DP
        CompositionLocalProvider(LocalDensity provides Density(outer.density * scale, outer.fontScale)) {
            Column(
                modifier =
                    Modifier.requiredSize(UiConfig.STEP_CARD_WIDTH, UiConfig.STEP_CARD_HEIGHT)
                        .clip(RoundedCornerShape(UiConfig.STEP_CARD_CORNER))
                        .backgroundMaterial(enable = true, style = Material.Regular)
                        .padding(UiConfig.STEP_CARD_PADDING),
                verticalArrangement = Arrangement.spacedBy(UiConfig.STEP_CARD_GAP),
            ) {
                Text(
                    text = stringResource(R.string.setup_step_of, progress.current + 1, progress.steps.size).uppercase(),
                    color = PicoTheme.colorScheme.labelSecondary,
                    style = GaiaType.label,
                )
                ProgressRow(progress)
                AlignStepPanel(state.align, state.plan, viewModel.alignActions, Modifier.fillMaxWidth().weight(1f))
            }
        }
    }
}

/** Each step as a numbered dot with its name: done ones checked off in green, the current one in the markers' cyan. */
@Composable
private fun ProgressRow(progress: SetupProgress) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(UiConfig.STEP_DOT_GAP),
    ) {
        progress.steps.forEachIndexed { i, kind ->
            if (i > 0) {
                Box(
                    Modifier.width(UiConfig.STEP_LINK)
                        .height(UiConfig.STEP_LINK_HEIGHT)
                        .background(if (i <= progress.current) VisualConfig.alignedDot else VisualConfig.secondaryButton),
                )
            }
            val done = i < progress.current
            val current = i == progress.current
            Box(
                modifier =
                    Modifier.size(UiConfig.STEP_DOT)
                        .clip(CircleShape)
                        .background(
                            when {
                                current -> VisualConfig.marker
                                done -> VisualConfig.alignedDot
                                else -> VisualConfig.secondaryButton
                            },
                        ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (done) stringResource(R.string.setup_done_mark) else (i + 1).toString(),
                    color = if (current || done) VisualConfig.onMarker else PicoTheme.colorScheme.labelSecondary,
                    style = GaiaType.caption,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                )
            }
            Text(
                text = stringResource(nameOf(kind)),
                color = if (current) PicoTheme.colorScheme.labelPrimary else PicoTheme.colorScheme.labelSecondary,
                style = GaiaType.caption,
                fontWeight = if (current) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1,
            )
        }
    }
}

private fun nameOf(kind: SetupStepKind): Int =
    when (kind) {
        SetupStepKind.FINDING -> R.string.setup_finding
        SetupStepKind.GROUND -> R.string.setup_ground
        SetupStepKind.FIRST_SPOT -> R.string.setup_first_spot
        SetupStepKind.SECOND_SPOT -> R.string.setup_second_spot
        SetupStepKind.NAMES -> R.string.setup_names
        SetupStepKind.MARKER_A -> R.string.setup_marker_a
        SetupStepKind.MARKER_B -> R.string.setup_marker_b
        SetupStepKind.CORNER_1 -> R.string.setup_corner_1
        SetupStepKind.CORNER_2 -> R.string.setup_corner_2
        SetupStepKind.SIDE -> R.string.setup_side
    }
