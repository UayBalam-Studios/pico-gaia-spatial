package com.uaybalam.gaia.ui.stage.garden.dock

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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
import com.uaybalam.gaia.core.tour.TourTarget
import com.uaybalam.gaia.domain.DockTool
import com.uaybalam.gaia.ui.theme.GaiaType
import com.uaybalam.gaia.ui.tour.tourTarget

/**
 * The dock's tool rail (UI-15). A tool whose phase hasn't arrived isn't shown; debug builds add Probes. While [walking], only Boundary
 * and Site answer (FR-17), so the rest dim. The rail never scrolls (the tester's call, 2026-11-21): the buttons share its height,
 * each at most its full height, so they all fit with the banner showing, and with Probes.
 */
@Composable
fun ToolRail(active: DockTool, hasProbes: Boolean, compact: Boolean, walking: Boolean, onTool: (DockTool) -> Unit, modifier: Modifier = Modifier) {
    // The buttons shrink while the banner shows (UI-15), and further when even that doesn't fit.
    val height = if (compact) UiConfig.DOCK_RAIL_BUTTON_COMPACT else UiConfig.DOCK_BUTTON_DP
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(UiConfig.DOCK_RAIL_GAP),
        horizontalAlignment = Alignment.Start,
    ) {
        RailButton(R.drawable.ic_gaia_add, R.string.tool_add, active == DockTool.ADD, height, walking, TourTarget.RAIL_ADD) {
            onTool(DockTool.ADD)
        }
        RailButton(R.drawable.ic_gaia_select, R.string.tool_select, active == DockTool.SELECT, height, walking, TourTarget.RAIL_SELECT) {
            onTool(DockTool.SELECT)
        }
        RailButton(R.drawable.ic_gaia_measure, R.string.tool_measure, active == DockTool.MEASURE, height, walking, TourTarget.RAIL_MEASURE) {
            onTool(DockTool.MEASURE)
        }
        RailButton(R.drawable.ic_gaia_boundary, R.string.tool_boundary, active == DockTool.BOUNDARY, height, target = TourTarget.RAIL_BOUNDARY) {
            onTool(DockTool.BOUNDARY)
        }
        RailButton(R.drawable.ic_gaia_marker_pin, R.string.tool_pins, active == DockTool.PINS, height, walking, TourTarget.RAIL_PINS) {
            onTool(DockTool.PINS)
        }
        RailButton(R.drawable.ic_gaia_sun, R.string.tool_sun, active == DockTool.SUN, height, walking, TourTarget.RAIL_SUN) {
            onTool(DockTool.SUN)
        }
        RailButton(R.drawable.ic_gaia_site, R.string.tool_site, active == DockTool.SITE, height, target = TourTarget.RAIL_SITE) {
            onTool(DockTool.SITE)
        }
        if (hasProbes) {
            RailButton(R.drawable.ic_gaia_probe, R.string.tool_probes, active == DockTool.PROBES, height, walking) { onTool(DockTool.PROBES) }
        }
    }
}

@Composable
private fun ColumnScope.RailButton(
    icon: Int,
    caption: Int,
    active: Boolean,
    height: Dp,
    dim: Boolean = false,
    target: TourTarget? = null,
    onClick: () -> Unit,
) {
    Column(
        modifier =
            (if (target != null) Modifier.tourTarget(target) else Modifier)
                // A share of the rail's height, never more than [height]: `size` keeps to the share when it's smaller.
                .weight(1f, fill = false)
                .size(UiConfig.DOCK_RAIL_BUTTON_WIDTH, height)
                .alpha(if (dim) UiConfig.DOCK_RAIL_DIM_ALPHA else 1f)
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
