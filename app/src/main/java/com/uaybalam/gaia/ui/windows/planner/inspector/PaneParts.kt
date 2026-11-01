package com.uaybalam.gaia.ui.windows.planner.inspector

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.IconButton
import com.pico.spatial.ui.design.IconButtonDefaults
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.uaybalam.gaia.R
import com.uaybalam.gaia.config.UiConfig
import com.uaybalam.gaia.ui.theme.GaiaButtons
import com.uaybalam.gaia.ui.theme.GaiaType

/** A pane's first row (UI-01): the back button, which returns to Summary, and its title. */
@Composable
internal fun PaneTitle(title: Int, onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(UiConfig.HEADER_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RoundButton(R.drawable.ic_gaia_back, R.string.back_to_summary, onBack)
        Text(text = stringResource(title), color = PicoTheme.colorScheme.labelPrimary, style = GaiaType.headline)
    }
}

@Composable
internal fun RoundButton(icon: Int, description: Int, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        size = IconButtonDefaults.iconButtonSize(UiConfig.BUTTON_DP),
        colors = GaiaButtons.roundIcon(),
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = stringResource(description),
            modifier = Modifier.size(UiConfig.BUTTON_ICON),
        )
    }
}

/** A section's caps label (UI-07, UI-08). */
@Composable
internal fun CapsLabel(text: Int) {
    Text(text = stringResource(text), color = PicoTheme.colorScheme.labelSecondary, style = GaiaType.label)
}
