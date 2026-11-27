package com.uaybalam.gaia.ui.stage.garden.dock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.uaybalam.gaia.R
import com.uaybalam.gaia.config.UiConfig
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.ui.theme.GaiaButtons
import com.uaybalam.gaia.ui.theme.GaiaType

/**
 * The dock's content area while the site is set up (headset feedback, 2026-11-27): the steps themselves are on the step card in
 * front of the user, since the dock stays where it is, so this says where to look and brings the card back on request.
 */
@Composable
fun SetupOnCard(onShowHere: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxHeight(),
        verticalArrangement = Arrangement.spacedBy(UiConfig.DOCK_PANEL_GAP),
    ) {
        Text(
            text = stringResource(R.string.setup_title).uppercase(),
            color = PicoTheme.colorScheme.labelSecondary,
            style = GaiaType.label,
        )
        Row(
            modifier =
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(UiConfig.DOCK_PANEL_CORNER))
                    .background(VisualConfig.rowFill)
                    .padding(UiConfig.DOCK_PANEL_PADDING),
            horizontalArrangement = Arrangement.spacedBy(UiConfig.DOCK_PANEL_GAP),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_gaia_marker_pin),
                contentDescription = null,
                modifier = Modifier.size(UiConfig.DOCK_ICON),
                tint = VisualConfig.marker,
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(UiConfig.DOCK_PANEL_ROW_GAP)) {
                Text(text = stringResource(R.string.setup_on_card), color = PicoTheme.colorScheme.labelPrimary, style = GaiaType.title)
                Text(text = stringResource(R.string.setup_on_card_body), color = PicoTheme.colorScheme.labelSecondary, style = GaiaType.body)
            }
        }
        Spacer(Modifier.weight(1f))
        Button(
            onClick = onShowHere,
            modifier = Modifier.fillMaxWidth(),
            size = ButtonDefaults.buttonSize(height = UiConfig.DOCK_BUTTON_DP),
            shape = GaiaButtons.pill,
            colors = GaiaButtons.secondary(),
        ) {
            Text(text = stringResource(R.string.setup_show_here))
        }
    }
}
