package com.uaybalam.gaia.ui.stage.garden.dock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.uaybalam.gaia.R
import com.uaybalam.gaia.config.UiConfig
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.ui.theme.GaiaButtons
import com.uaybalam.gaia.ui.theme.GaiaType

/** What the Site panel's buttons do. */
class SiteActions(
    val onRealign: () -> Unit,
    val onRealignCorners: () -> Unit,
    val onChangeMarkers: () -> Unit,
    val onGroundCheck: () -> Unit,
    val onDetectGround: (Boolean) -> Unit,
    val onTour: () -> Unit,
)

/** How the plan's anchors stand (FR-07, UI-18). */
enum class AnchorsState { SAVED, NOT_SAVED, COULD_NOT_SAVE }

/**
 * The Site panel (UI-18, mockup 11): the status card, Re-align with markers, Re-align by two corners (with a boundary), Change
 * markers, Ground check, and Detect ground where the platform can find floors.
 */
@Composable
fun SitePanel(
    source: String,
    residual: String,
    markers: String,
    anchors: AnchorsState,
    hasBoundary: Boolean,
    canDetect: Boolean,
    detect: Boolean,
    actions: SiteActions,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(UiConfig.DOCK_PANEL_ROW_GAP),
    ) {
        Column(
            modifier =
                Modifier.fillMaxWidth()
                    .heightIn(min = UiConfig.DOCK_STATUS_CARD)
                    .clip(RoundedCornerShape(UiConfig.DOCK_PANEL_CORNER))
                    .background(VisualConfig.rowFill)
                    .padding(UiConfig.DOCK_PANEL_PADDING),
            verticalArrangement = Arrangement.spacedBy(UiConfig.ROW_GAP),
        ) {
            Row(Modifier.fillMaxWidth()) {
                Text(text = source, color = PicoTheme.colorScheme.labelPrimary, style = GaiaType.title)
                Spacer(Modifier.weight(1f))
                Text(text = residual, color = PicoTheme.colorScheme.labelSecondary, style = GaiaType.body)
            }
            Text(text = markers, color = PicoTheme.colorScheme.labelSecondary, style = GaiaType.body, maxLines = 1)
            AnchorsLine(anchors)
        }
        SiteButton(R.string.realign_markers, actions.onRealign, Modifier.fillMaxWidth())
        if (hasBoundary) SiteButton(R.string.realign_corners, actions.onRealignCorners, Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(UiConfig.DOCK_PANEL_ROW_GAP)) {
            SiteButton(R.string.change_markers, actions.onChangeMarkers, Modifier.weight(1f))
            SiteButton(R.string.ground_check, actions.onGroundCheck, Modifier.weight(1f))
        }
        if (canDetect) SwitchRow(stringResource(R.string.detect_ground), detect, actions.onDetectGround)
        SiteButton(R.string.site_tour, actions.onTour, Modifier.fillMaxWidth())
    }
}

@Composable
private fun AnchorsLine(anchors: AnchorsState) {
    val text =
        when (anchors) {
            AnchorsState.SAVED -> R.string.anchors_saved
            AnchorsState.NOT_SAVED -> R.string.anchors_not_saved
            AnchorsState.COULD_NOT_SAVE -> R.string.anchors_unsaved
        }
    Text(
        text = stringResource(text),
        color = if (anchors == AnchorsState.SAVED) VisualConfig.anchorsSaved else PicoTheme.colorScheme.labelSecondary,
        style = GaiaType.body,
    )
}

@Composable
private fun SiteButton(text: Int, onClick: () -> Unit, modifier: Modifier) {
    Button(
        onClick = onClick,
        modifier = modifier,
        size = ButtonDefaults.buttonSize(height = UiConfig.DOCK_BUTTON_DP),
        shape = GaiaButtons.pill,
        colors = GaiaButtons.row(),
    ) {
        Text(text = stringResource(text))
    }
}
