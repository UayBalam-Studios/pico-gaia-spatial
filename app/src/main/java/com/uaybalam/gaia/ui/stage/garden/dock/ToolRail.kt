package com.uaybalam.gaia.ui.stage.garden.dock

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect
import com.uaybalam.gaia.R
import com.uaybalam.gaia.config.UiConfig
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.domain.DockTool
import com.uaybalam.gaia.ui.theme.GaiaType

/** The dock's tool rail (UI-15). A tool whose phase hasn't arrived isn't shown; debug builds add Probes. */
@Composable
fun ToolRail(active: DockTool, hasProbes: Boolean, compact: Boolean, onTool: (DockTool) -> Unit, modifier: Modifier = Modifier) {
    // The buttons shrink while the banner shows (UI-15).
    val height = if (compact) UiConfig.DOCK_RAIL_BUTTON_COMPACT else UiConfig.DOCK_BUTTON_DP
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(UiConfig.DOCK_RAIL_GAP),
        horizontalAlignment = Alignment.Start,
    ) {
        RailButton(R.drawable.ic_gaia_add, R.string.tool_add, active == DockTool.ADD, height) { onTool(DockTool.ADD) }
        RailButton(R.drawable.ic_gaia_select, R.string.tool_select, active == DockTool.SELECT, height) { onTool(DockTool.SELECT) }
        RailButton(R.drawable.ic_gaia_site, R.string.tool_site, active == DockTool.SITE, height) { onTool(DockTool.SITE) }
        if (hasProbes) {
            RailButton(R.drawable.ic_gaia_sun, R.string.tool_probes, active == DockTool.PROBES, height) { onTool(DockTool.PROBES) }
        }
    }
}

@Composable
private fun RailButton(icon: Int, caption: Int, active: Boolean, height: Dp, onClick: () -> Unit) {
    Column(
        modifier =
            Modifier.size(UiConfig.DOCK_RAIL_BUTTON_WIDTH, height)
                .clip(RoundedCornerShape(UiConfig.DOCK_RAIL_CORNER))
                .spatialHoverEffect()
                .clickable(onClick = onClick)
                .background(if (active) VisualConfig.selectedButton else Color.Transparent),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = PicoTheme.colorScheme.labelPrimary,
            modifier = Modifier.size(UiConfig.DOCK_RAIL_ICON),
        )
        Text(
            text = stringResource(caption),
            color = PicoTheme.colorScheme.labelPrimary,
            style = GaiaType.caption,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}
