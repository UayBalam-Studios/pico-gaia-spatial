package com.uaybalam.gaia.ui.windows.planner

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonChip
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.ChipsDefaults
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.IconButton
import com.pico.spatial.ui.design.IconButtonDefaults
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect
import com.uaybalam.gaia.R
import com.uaybalam.gaia.config.UiConfig
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.core.tour.TourTarget
import com.uaybalam.gaia.domain.InspectorPane
import com.uaybalam.gaia.domain.OpenSource
import com.uaybalam.gaia.ui.theme.GaiaButtons
import com.uaybalam.gaia.ui.theme.GaiaType
import com.uaybalam.gaia.ui.tour.tourTarget

/**
 * The header (UI-02): the app mark, the name and plan, which opens Plans, the plot chip, which opens Plot, Undo, Redo, Add items,
 * Shopping list, Plans, Settings and "Go to garden". [pane] is the pane on screen, whose button shows selected.
 */
@Composable
fun Header(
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
    Row(
        modifier = modifier.fillMaxWidth().height(UiConfig.HEADER_HEIGHT),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppMark()
        Spacer(Modifier.width(UiConfig.HEADER_ICON_GAP))
        NameButton(planName, onOpenPlans, Modifier.tourTarget(TourTarget.PLAN_NAME))
        Spacer(Modifier.width(UiConfig.HEADER_ICON_GAP))
        PlotChip(plotChip, onOpenPlot, Modifier.tourTarget(TourTarget.PLOT_CHIP))
        Spacer(Modifier.weight(1f))
        UndoRedo(canUndo, canRedo, onUndo, onRedo, UiConfig.HEADER_ICON_GAP)
        Spacer(Modifier.width(UiConfig.HEADER_ICON_GAP))
        Box(
            Modifier.size(UiConfig.HEADER_DIVIDER_W, UiConfig.HEADER_DIVIDER_H)
                .background(VisualConfig.headerDivider),
        )
        Spacer(Modifier.width(UiConfig.HEADER_ICON_GAP))
        PaneButtons(pane, onToggleAdd, onToggleShopping, onTogglePlans, onToggleSettings)
        Spacer(Modifier.width(UiConfig.HEADER_GAP))
        GoToGardenButton(onGoToGarden, Modifier.tourTarget(TourTarget.GO_TO_GARDEN))
    }
}

/** Undo and Redo side by side, one tour target (UI-02). */
@Composable
internal fun UndoRedo(canUndo: Boolean, canRedo: Boolean, onUndo: () -> Unit, onRedo: () -> Unit, gap: Dp) {
    Row(Modifier.tourTarget(TourTarget.UNDO_REDO), horizontalArrangement = Arrangement.spacedBy(gap)) {
        HeaderIcon(R.drawable.ic_gaia_undo, R.string.undo, canUndo, onUndo)
        HeaderIcon(R.drawable.ic_gaia_redo, R.string.redo, canRedo, onRedo)
    }
}

/** Add items, Shopping list, Plans and Settings, each a tour target; the one whose pane is on screen shows selected (UI-02). */
@Composable
internal fun PaneButtons(
    pane: InspectorPane,
    onToggleAdd: () -> Unit,
    onToggleShopping: () -> Unit,
    onTogglePlans: () -> Unit,
    onToggleSettings: () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(UiConfig.HEADER_ICON_GAP)) {
        val add = Modifier.tourTarget(TourTarget.ADD_ITEMS)
        HeaderIcon(R.drawable.ic_gaia_add_items, R.string.add_items, true, onToggleAdd, pane == InspectorPane.ADD, add)
        val shopping = Modifier.tourTarget(TourTarget.SHOPPING)
        HeaderIcon(R.drawable.ic_gaia_cart, R.string.shopping_title, true, onToggleShopping, pane == InspectorPane.SHOPPING, shopping)
        HeaderIcon(R.drawable.ic_gaia_plans, R.string.plans_title, true, onTogglePlans, pane == InspectorPane.PLANS, Modifier.tourTarget(TourTarget.PLANS))
        val settings = Modifier.tourTarget(TourTarget.SETTINGS)
        HeaderIcon(R.drawable.ic_gaia_settings, R.string.settings_title, true, onToggleSettings, pane == InspectorPane.SETTINGS, settings)
    }
}

/** The header's primary pill (UI-02). */
@Composable
internal fun GoToGardenButton(onGoToGarden: (OpenSource) -> Unit, modifier: Modifier = Modifier) {
    Button(
        onClick = { onGoToGarden(OpenSource.BUTTON) },
        modifier = modifier,
        size = ButtonDefaults.buttonSize(width = UiConfig.GO_BUTTON_WIDTH, height = UiConfig.BUTTON_DP),
        shape = GaiaButtons.pill,
        colors = GaiaButtons.primary(),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(UiConfig.BUTTON_ICON_GAP),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_gaia_sprout),
                contentDescription = null,
                modifier = Modifier.size(UiConfig.BUTTON_ICON),
            )
            Text(text = stringResource(R.string.go_to_garden))
        }
    }
}

/** "Gaia" over the plan's name, which opens the Plans pane (UI-02). */
@Composable
internal fun NameButton(planName: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val description = stringResource(R.string.open_plans)
    Column(
        modifier =
            modifier.height(UiConfig.BUTTON_DP)
                .widthIn(max = UiConfig.HEADER_NAME_MAX)
                .clip(RoundedCornerShape(UiConfig.HEADER_NAME_CORNER))
                .spatialHoverEffect()
                .clickable(onClickLabel = description, onClick = onClick)
                .padding(horizontal = UiConfig.HEADER_NAME_PADDING),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.app_name),
            color = PicoTheme.colorScheme.labelPrimary,
            style = GaiaType.title,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(UiConfig.HEADER_CHEVRON_GAP),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = planName,
                color = PicoTheme.colorScheme.labelSecondary,
                style = GaiaType.body,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Icon(
                painter = painterResource(R.drawable.ic_gaia_chevron_down),
                contentDescription = null,
                tint = PicoTheme.colorScheme.labelSecondary,
                modifier = Modifier.size(UiConfig.HEADER_CHEVRON),
            )
        }
    }
}

/** The plot's size, area and source, which opens the Plot pane (UI-02). */
@Composable
internal fun PlotChip(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val description = stringResource(R.string.plot_chip_cd)
    ButtonChip(
        label = { Text(text = text, style = GaiaType.body, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        onClick = onClick,
        modifier = modifier.semantics { contentDescription = description },
        leadingIcon = {
            Icon(
                painter = painterResource(R.drawable.ic_gaia_plot),
                contentDescription = null,
                modifier = Modifier.size(UiConfig.PLOT_CHIP_ICON),
            )
        },
        colors = ChipsDefaults.chipColors(PicoTheme.colorScheme.labelPrimary, VisualConfig.plotChipFill),
        chipSize = ChipsDefaults.chipSize(UiConfig.BUTTON_DP),
    )
}

@Composable
internal fun HeaderIcon(
    icon: Int,
    description: Int,
    enabled: Boolean,
    onClick: () -> Unit,
    selected: Boolean = false,
    modifier: Modifier = Modifier,
) {
    IconButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        size = IconButtonDefaults.iconButtonSize(UiConfig.BUTTON_DP),
        colors = GaiaButtons.headerIcon(selected),
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = stringResource(description),
            modifier = Modifier.size(UiConfig.BUTTON_ICON),
        )
    }
}

/** A `PH_` square of the app mark's color with its initial, until Phase 8's studio mark (UI-02). */
@Composable
internal fun AppMark() {
    Box(
        modifier =
            Modifier.size(UiConfig.APP_MARK)
                .clip(RoundedCornerShape(UiConfig.APP_MARK_CORNER))
                .background(VisualConfig.appMark),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = stringResource(R.string.ph_app_mark), color = VisualConfig.onAppMark, style = GaiaType.title)
    }
}
