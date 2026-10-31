package com.uaybalam.gaia.ui.stage.garden.dock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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

/** The dock's top bar (UI-15), static in Phase 1: the plan name, "Not aligned", the cost, Pin dock and Leave garden. */
@Composable
fun DockTopBar(pinned: Boolean, onTogglePin: () -> Unit, onLeave: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().height(UiConfig.DOCK_TOP_BAR),
        horizontalArrangement = Arrangement.spacedBy(UiConfig.HEADER_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.plan_first_name),
            color = PicoTheme.colorScheme.labelPrimary,
            style = GaiaType.title,
        )
        AlignmentChip()
        Spacer(Modifier.weight(1f))
        Text(
            text = stringResource(R.string.est_price, stringResource(R.string.cost_zero)),
            color = VisualConfig.accent,
            style = GaiaType.title,
        )
        IconButton(
            onClick = onTogglePin,
            size = IconButtonDefaults.iconButtonSize(UiConfig.DOCK_BUTTON_DP),
            colors = GaiaButtons.roundIcon(selected = pinned),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_gaia_pin),
                contentDescription = stringResource(R.string.pin_dock),
                modifier = Modifier.size(UiConfig.DOCK_ICON),
            )
        }
        Button(
            onClick = onLeave,
            size = ButtonDefaults.buttonSize(width = UiConfig.DOCK_LEAVE_WIDTH, height = UiConfig.DOCK_BUTTON_DP),
            shape = GaiaButtons.pill,
            colors = GaiaButtons.primary(),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(UiConfig.BUTTON_ICON_GAP),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_gaia_leave),
                    contentDescription = null,
                    modifier = Modifier.size(UiConfig.BUTTON_ICON),
                )
                Text(text = stringResource(R.string.leave_garden))
            }
        }
    }
}

/** The alignment chip before the flow starts (UI-15): a white dot at 60% on white 10%. */
@Composable
private fun AlignmentChip() {
    Row(
        modifier =
            Modifier.height(UiConfig.DOCK_CHIP_HEIGHT)
                .clip(RoundedCornerShape(UiConfig.DOCK_CHIP_HEIGHT))
                .background(VisualConfig.alignChipFill)
                .padding(horizontal = UiConfig.DOCK_CHIP_PADDING),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(UiConfig.DOCK_CHIP_DOT).clip(CircleShape).background(VisualConfig.alignChipDot))
        Spacer(Modifier.width(UiConfig.BUTTON_ICON_GAP))
        Text(
            text = stringResource(R.string.not_aligned),
            color = PicoTheme.colorScheme.labelPrimary,
            style = GaiaType.caption,
        )
    }
}
