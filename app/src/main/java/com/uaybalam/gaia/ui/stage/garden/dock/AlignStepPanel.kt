package com.uaybalam.gaia.ui.stage.garden.dock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import com.pico.spatial.ui.design.IconButton
import com.pico.spatial.ui.design.IconButtonDefaults
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.uaybalam.gaia.R
import com.uaybalam.gaia.config.UiConfig
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.ui.theme.GaiaButtons
import com.uaybalam.gaia.ui.theme.GaiaType

/** The ground check in the dock's content area (UI-18), or its button once it's done. */
@Composable
fun AlignStepPanel(
    groundChecked: Boolean,
    onRaise: () -> Unit,
    onLower: () -> Unit,
    onLooksRight: () -> Unit,
    onGroundCheck: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (groundChecked) {
        Button(
            onClick = onGroundCheck,
            modifier = modifier.fillMaxWidth(),
            size = ButtonDefaults.buttonSize(height = UiConfig.DOCK_BUTTON_DP),
            shape = GaiaButtons.pill,
            colors = GaiaButtons.secondary(),
        ) {
            Text(text = stringResource(R.string.ground_check))
        }
        return
    }
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(UiConfig.DOCK_PANEL_CORNER))
                .background(VisualConfig.inspectorFill)
                .padding(UiConfig.DOCK_PANEL_PADDING),
        verticalArrangement = Arrangement.spacedBy(UiConfig.DOCK_PANEL_GAP),
    ) {
        Text(
            text = stringResource(R.string.ground_check_title),
            color = PicoTheme.colorScheme.labelPrimary,
            style = GaiaType.title,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(UiConfig.DOCK_PANEL_GAP),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StepButton(R.drawable.ic_gaia_raise, R.string.raise, onRaise)
            StepButton(R.drawable.ic_gaia_lower, R.string.lower, onLower)
            Button(
                onClick = onLooksRight,
                modifier = Modifier.weight(1f),
                size = ButtonDefaults.buttonSize(height = UiConfig.DOCK_BUTTON_DP),
                shape = GaiaButtons.pill,
                colors = GaiaButtons.primary(),
            ) {
                Text(text = stringResource(R.string.looks_right))
            }
        }
    }
}

@Composable
private fun StepButton(icon: Int, label: Int, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
            onClick = onClick,
            size = IconButtonDefaults.iconButtonSize(UiConfig.DOCK_BUTTON_DP),
            colors = GaiaButtons.roundIcon(),
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = stringResource(label),
                modifier = Modifier.size(UiConfig.DOCK_ICON),
            )
        }
        Text(text = stringResource(label), color = PicoTheme.colorScheme.labelPrimary, style = GaiaType.caption)
    }
}
