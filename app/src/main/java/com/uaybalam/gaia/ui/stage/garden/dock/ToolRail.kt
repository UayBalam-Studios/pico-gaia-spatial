package com.uaybalam.gaia.ui.stage.garden.dock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.uaybalam.gaia.config.UiConfig
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.ui.theme.GaiaType

/** The dock's tool rail (UI-15). A tool whose phase hasn't arrived isn't shown, so Phase 1 has Site, always active. */
@Composable
fun ToolRail(modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.Start) {
        Column(
            modifier =
                Modifier.size(UiConfig.DOCK_RAIL_BUTTON_WIDTH, UiConfig.DOCK_BUTTON_DP)
                    .clip(RoundedCornerShape(UiConfig.DOCK_RAIL_CORNER))
                    .background(VisualConfig.selectedButton),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_gaia_site),
                contentDescription = null,
                tint = PicoTheme.colorScheme.labelPrimary,
                modifier = Modifier.size(UiConfig.DOCK_RAIL_ICON),
            )
            Text(
                text = stringResource(R.string.tool_site),
                color = PicoTheme.colorScheme.labelPrimary,
                style = GaiaType.caption,
            )
        }
    }
}
