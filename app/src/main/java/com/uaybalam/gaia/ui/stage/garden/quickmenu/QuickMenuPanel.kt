package com.uaybalam.gaia.ui.stage.garden.quickmenu

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.IconButton
import com.pico.spatial.ui.design.IconButtonDefaults
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.material.backgroundMaterial
import com.pico.spatial.ui.platform.Material
import com.uaybalam.gaia.R
import com.uaybalam.gaia.config.UiConfig
import com.uaybalam.gaia.core.config.QuickMenuConfig
import com.uaybalam.gaia.domain.QuickAction
import com.uaybalam.gaia.ui.stage.garden.GardenViewModel
import com.uaybalam.gaia.ui.theme.GaiaButtons
import com.uaybalam.gaia.ui.theme.GaiaType

/**
 * An item's quick menu (2026-11-25, the human's ask): a long pinch on an item opens it between the user and the item, so a hand
 * can turn, raise, lower, bring, duplicate or delete it without going back to the dock. The same actions as the dock's Item panel,
 * in its cells; `QuickMenuPlacer` places and hides the panel. Laid out at the dock's scale, so its buttons are the dock's size.
 */
@Composable
fun QuickMenuPanel(viewModel: GardenViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    if (state.quickMenuUid == null) return
    BoxWithConstraints(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val outer = LocalDensity.current
        val scale = maxWidth.value / QuickMenuConfig.W_DP
        CompositionLocalProvider(LocalDensity provides Density(outer.density * scale, outer.fontScale)) {
            Row(
                modifier =
                    Modifier.requiredSize(UiConfig.QUICK_MENU_WIDTH, UiConfig.QUICK_MENU_HEIGHT)
                        .clip(RoundedCornerShape(UiConfig.QUICK_MENU_CORNER))
                        .backgroundMaterial(enable = true, style = Material.Regular)
                        .padding(UiConfig.QUICK_MENU_PADDING),
                horizontalArrangement = Arrangement.spacedBy(UiConfig.DOCK_ACTION_GAP, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val act = viewModel::onQuickAction
                MenuCell(R.drawable.ic_gaia_rotate_90, R.string.cap_rot_90, R.string.rotate_cw_90) { act(QuickAction.TURN) }
                MenuCell(R.drawable.ic_gaia_raise, R.string.raise, R.string.raise) { act(QuickAction.RAISE) }
                MenuCell(R.drawable.ic_gaia_lower, R.string.lower, R.string.lower) { act(QuickAction.LOWER) }
                MenuCell(R.drawable.ic_gaia_bring_here, R.string.bring_here, R.string.bring_here, enabled = state.hasHeadPose) {
                    act(QuickAction.BRING_HERE)
                }
                MenuCell(R.drawable.ic_gaia_duplicate, R.string.duplicate, R.string.duplicate) { act(QuickAction.DUPLICATE) }
                MenuCell(R.drawable.ic_gaia_delete, R.string.delete, R.string.delete, danger = true) { act(QuickAction.DELETE) }
                MenuCell(R.drawable.ic_gaia_close, R.string.close, R.string.close) { act(QuickAction.CLOSE) }
            }
        }
    }
}

/** One button with its caption, as in the dock's Item panel. */
@Composable
private fun MenuCell(
    icon: Int,
    caption: Int,
    description: Int,
    enabled: Boolean = true,
    danger: Boolean = false,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier.width(UiConfig.DOCK_ACTION_CELL_W).height(UiConfig.DOCK_ACTION_CELL_H),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        IconButton(
            onClick = onClick,
            enabled = enabled,
            size = IconButtonDefaults.iconButtonSize(UiConfig.DOCK_BUTTON_DP),
            colors = if (danger) GaiaButtons.dangerIcon() else GaiaButtons.roundIcon(),
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = stringResource(description),
                modifier = Modifier.size(UiConfig.DOCK_ICON),
            )
        }
        Text(text = stringResource(caption), color = PicoTheme.colorScheme.labelPrimary, style = GaiaType.caption, maxLines = 1)
    }
}
