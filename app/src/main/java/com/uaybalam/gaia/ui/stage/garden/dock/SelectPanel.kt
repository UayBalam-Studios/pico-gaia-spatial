package com.uaybalam.gaia.ui.stage.garden.dock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.uaybalam.gaia.R
import com.uaybalam.gaia.config.PlatformConfig
import com.uaybalam.gaia.config.UiConfig
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.ui.theme.GaiaType

/** The Select tool with nothing selected (UI-17, mockup 10): the hint, the plan's count and cost, and two switches. */
@Composable
fun SelectPanel(
    summary: String,
    fadeItems: Boolean,
    showLabels: Boolean,
    onFadeItems: (Boolean) -> Unit,
    onShowLabels: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(UiConfig.DOCK_PANEL_ROW_GAP),
    ) {
        Column(
            modifier =
                Modifier.fillMaxWidth()
                    .height(UiConfig.DOCK_SELECT_CARD)
                    .clip(RoundedCornerShape(UiConfig.DOCK_PANEL_CORNER))
                    .background(VisualConfig.rowFill)
                    .padding(UiConfig.DOCK_PANEL_PADDING),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_gaia_select),
                contentDescription = null,
                tint = PicoTheme.colorScheme.labelPrimary,
                modifier = Modifier.size(UiConfig.DOCK_ICON),
            )
            Text(text = stringResource(R.string.tap_item_hint), color = PicoTheme.colorScheme.labelPrimary, style = GaiaType.title)
            Text(text = summary, color = PicoTheme.colorScheme.labelSecondary, style = GaiaType.body)
        }
        if (PlatformConfig.FADES_ON) SwitchRow(stringResource(R.string.fade_items), fadeItems, onFadeItems)
        SwitchRow(stringResource(R.string.labels), showLabels, onShowLabels)
    }
}

@Composable
internal fun SwitchRow(title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .height(UiConfig.DOCK_SWITCH_ROW)
                .clip(RoundedCornerShape(UiConfig.DOCK_PANEL_CORNER))
                .background(VisualConfig.rowFill)
                .padding(horizontal = UiConfig.DOCK_PANEL_PADDING),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = title, color = PicoTheme.colorScheme.labelPrimary, style = GaiaType.body, modifier = Modifier.weight(1f))
        GaiaSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
