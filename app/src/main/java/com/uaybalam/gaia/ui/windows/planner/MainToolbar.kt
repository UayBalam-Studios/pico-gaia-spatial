package com.uaybalam.gaia.ui.windows.planner

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.IconButton
import com.pico.spatial.ui.design.IconButtonDefaults
import com.uaybalam.gaia.config.UiConfig
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.ui.theme.GaiaButtons

/** One toolbar button: its icon, its name for content descriptions, and whether it's on. */
class ToolbarButton(val icon: Int, val label: Int, val onClick: () -> Unit, val selected: Boolean = false)

/**
 * The main area's toolbar (UI-11's "3D view", UI-11b's map buttons): a 72 dp pill of 56 dp IconButtons, groups split by
 * 1 × 32 dp dividers.
 */
@Composable
fun MainToolbar(name: Int, groups: List<List<ToolbarButton>>, modifier: Modifier = Modifier) {
    val description = stringResource(name)
    Row(
        modifier =
            modifier
                .height(UiConfig.MAIN_BAR_HEIGHT)
                .clip(GaiaButtons.pill)
                .background(VisualConfig.previewBar)
                .padding(UiConfig.MAIN_BAR_PADDING)
                .semantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(UiConfig.MAIN_BAR_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        groups.forEachIndexed { index, group ->
            if (index > 0) {
                Box(Modifier.size(UiConfig.MAIN_BAR_DIVIDER_W, UiConfig.MAIN_BAR_DIVIDER_H).background(VisualConfig.previewBarDivider))
            }
            group.forEach { button ->
                IconButton(
                    onClick = button.onClick,
                    size = IconButtonDefaults.iconButtonSize(UiConfig.BUTTON_DP),
                    colors = GaiaButtons.barIcon(button.selected),
                ) {
                    Icon(
                        painter = painterResource(button.icon),
                        contentDescription = stringResource(button.label),
                        modifier = Modifier.size(UiConfig.BUTTON_ICON),
                    )
                }
            }
        }
    }
}
