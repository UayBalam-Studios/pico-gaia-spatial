package com.uaybalam.gaia.ui.stage.garden.menu

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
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
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonColors
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.IconButton
import com.pico.spatial.ui.design.IconButtonDefaults
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.material.backgroundMaterial
import com.pico.spatial.ui.platform.Material
import com.uaybalam.gaia.R
import com.uaybalam.gaia.config.UiConfig
import com.uaybalam.gaia.core.config.GardenMenuConfig
import com.uaybalam.gaia.domain.GardenMenuAction
import com.uaybalam.gaia.ui.stage.garden.GardenViewModel
import com.uaybalam.gaia.ui.theme.GaiaButtons
import com.uaybalam.gaia.ui.theme.GaiaType

/**
 * The garden menu (2026-11-27, the human's ask: leaving the garden and then closing Gaia took the dock, then the window): a press
 * held on empty ground opens it in front of the user. Leave garden goes back to the planner window; Close Gaia leaves and closes the
 * app, saving the plan first; Bring the dock here and Hide plan are the dock's own. Laid out at the dock's scale; `GardenMenuPlacer`
 * places and hides the panel.
 */
@Composable
fun GardenMenuPanel(viewModel: GardenViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    if (!state.gardenMenuOpen) return
    BoxWithConstraints(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val outer = LocalDensity.current
        val scale = maxWidth.value / GardenMenuConfig.W_DP
        CompositionLocalProvider(LocalDensity provides Density(outer.density * scale, outer.fontScale)) {
            Column(
                modifier =
                    Modifier.requiredSize(UiConfig.GARDEN_MENU_WIDTH, UiConfig.GARDEN_MENU_HEIGHT)
                        .clip(RoundedCornerShape(UiConfig.GARDEN_MENU_CORNER))
                        .backgroundMaterial(enable = true, style = Material.Regular)
                        .padding(UiConfig.GARDEN_MENU_PADDING),
                verticalArrangement = Arrangement.spacedBy(UiConfig.GARDEN_MENU_GAP),
            ) {
                val act = viewModel::onGardenMenu
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = stringResource(R.string.garden_menu_title), color = PicoTheme.colorScheme.labelPrimary, style = GaiaType.title)
                        Text(text = stringResource(R.string.garden_menu_saved), color = PicoTheme.colorScheme.labelSecondary, style = GaiaType.caption)
                    }
                    IconButton(
                        onClick = { act(GardenMenuAction.CLOSE) },
                        size = IconButtonDefaults.iconButtonSize(UiConfig.DOCK_BUTTON_DP),
                        colors = GaiaButtons.roundIcon(),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_gaia_close),
                            contentDescription = stringResource(R.string.close),
                            modifier = Modifier.size(UiConfig.DOCK_ICON),
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(UiConfig.GARDEN_MENU_GAP)) {
                    MenuButton(R.drawable.ic_gaia_leave, R.string.leave_garden, GaiaButtons.primary()) { act(GardenMenuAction.LEAVE) }
                    MenuButton(R.drawable.ic_gaia_close, R.string.close_gaia, GaiaButtons.danger()) { act(GardenMenuAction.CLOSE_APP) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(UiConfig.GARDEN_MENU_GAP)) {
                    MenuButton(R.drawable.ic_gaia_call_dock, R.string.bring_dock, GaiaButtons.secondary()) { act(GardenMenuAction.BRING_DOCK) }
                    MenuButton(
                        if (state.planHidden) R.drawable.ic_gaia_eye_off else R.drawable.ic_gaia_eye,
                        if (state.planHidden) R.string.show_plan else R.string.hide_plan,
                        GaiaButtons.secondary(),
                    ) {
                        act(GardenMenuAction.HIDE_PLAN)
                    }
                }
            }
        }
    }
}

/** One of the menu's pill buttons, half the row wide, with its icon and words. */
@Composable
private fun RowScope.MenuButton(icon: Int, text: Int, colors: ButtonColors, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.weight(1f).height(UiConfig.GARDEN_MENU_BUTTON),
        size = ButtonDefaults.buttonSize(height = UiConfig.GARDEN_MENU_BUTTON),
        shape = GaiaButtons.pill,
        colors = colors,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(UiConfig.BUTTON_ICON_GAP), verticalAlignment = Alignment.CenterVertically) {
            Icon(painter = painterResource(icon), contentDescription = null, modifier = Modifier.size(UiConfig.BUTTON_ICON))
            Text(text = stringResource(text), maxLines = 1)
        }
    }
}
