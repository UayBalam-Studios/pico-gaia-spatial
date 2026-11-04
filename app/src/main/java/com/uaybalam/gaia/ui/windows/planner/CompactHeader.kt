package com.uaybalam.gaia.ui.windows.planner

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.uaybalam.gaia.R
import com.uaybalam.gaia.config.UiConfig
import com.uaybalam.gaia.domain.InspectorPane
import com.uaybalam.gaia.domain.OpenSource

/**
 * The header of the narrow PlannerWindow beside the Garden volume (the mockup "PlannerWindow + Garden volume"): [Header]'s parts
 * in two rows. The first holds the app mark, the name and plan, Undo, Redo and "Go to garden"; the second the plot chip and
 * Add items, Shopping list, Plans and Settings. [pane] is the pane on screen, whose button shows selected.
 */
@Composable
fun CompactHeader(
    planName: String,
    plotChip: String,
    canUndo: Boolean,
    canRedo: Boolean,
    pane: InspectorPane,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onOpenPlans: () -> Unit,
    onOpenPlot: () -> Unit,
    onToggleAdd: () -> Unit,
    onToggleShopping: () -> Unit,
    onTogglePlans: () -> Unit,
    onToggleSettings: () -> Unit,
    onGoToGarden: (OpenSource) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(UiConfig.SECTION_GAP)) {
        Row(
            modifier = Modifier.fillMaxWidth().height(UiConfig.BUTTON_DP),
            horizontalArrangement = Arrangement.spacedBy(UiConfig.HEADER_GAP),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppMark()
            NameButton(planName, onOpenPlans)
            Spacer(Modifier.weight(1f))
            HeaderIcon(R.drawable.ic_gaia_undo, R.string.undo, canUndo, onUndo)
            HeaderIcon(R.drawable.ic_gaia_redo, R.string.redo, canRedo, onRedo)
            GoToGardenButton(onGoToGarden)
        }
        Row(
            modifier = Modifier.fillMaxWidth().height(UiConfig.BUTTON_DP),
            horizontalArrangement = Arrangement.spacedBy(UiConfig.HEADER_ICON_GAP),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // The chip takes what the buttons leave, and its text ends in "…" only past that.
            Box(Modifier.weight(1f)) { PlotChip(plotChip, onOpenPlot) }
            HeaderIcon(R.drawable.ic_gaia_add_items, R.string.add_items, true, onToggleAdd, pane == InspectorPane.ADD)
            HeaderIcon(R.drawable.ic_gaia_cart, R.string.shopping_title, true, onToggleShopping, pane == InspectorPane.SHOPPING)
            HeaderIcon(R.drawable.ic_gaia_plans, R.string.plans_title, true, onTogglePlans, pane == InspectorPane.PLANS)
            HeaderIcon(R.drawable.ic_gaia_settings, R.string.settings_title, true, onToggleSettings, pane == InspectorPane.SETTINGS)
        }
    }
}
