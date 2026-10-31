package com.uaybalam.gaia.ui.stage.garden.dock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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

/** The Site panel in Phase 2 (UI-18): the status card and Ground check. Re-align and Change markers arrive in Phase 3. */
@Composable
fun SitePanel(
    source: String,
    residual: String,
    markers: String,
    onGroundCheck: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(UiConfig.DOCK_PANEL_ROW_GAP),
    ) {
        Column(
            modifier =
                Modifier.fillMaxWidth()
                    .height(UiConfig.DOCK_STATUS_CARD)
                    .clip(RoundedCornerShape(UiConfig.DOCK_PANEL_CORNER))
                    .background(VisualConfig.rowFill)
                    .padding(UiConfig.DOCK_PANEL_PADDING),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(Modifier.fillMaxWidth()) {
                Text(text = source, color = PicoTheme.colorScheme.labelPrimary, style = GaiaType.title)
                Spacer(Modifier.weight(1f))
                Text(text = residual, color = PicoTheme.colorScheme.labelSecondary, style = GaiaType.body)
            }
            Text(text = markers, color = PicoTheme.colorScheme.labelSecondary, style = GaiaType.body, maxLines = 1)
            Text(text = stringResource(R.string.anchors_not_saved), color = PicoTheme.colorScheme.labelSecondary, style = GaiaType.caption)
        }
        Button(
            onClick = onGroundCheck,
            modifier = Modifier.fillMaxWidth(),
            size = ButtonDefaults.buttonSize(height = UiConfig.DOCK_BUTTON_DP),
            shape = GaiaButtons.pill,
            colors = GaiaButtons.secondary(),
        ) {
            Text(text = stringResource(R.string.ground_check))
        }
    }
}
