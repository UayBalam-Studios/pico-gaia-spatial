package com.uaybalam.gaia.ui.windows.planner.inspector

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.IconButton
import com.pico.spatial.ui.design.IconButtonDefaults
import com.pico.spatial.ui.design.ListItem
import com.pico.spatial.ui.design.ListItemDefaults
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect
import com.uaybalam.gaia.R
import com.uaybalam.gaia.config.UiConfig
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.core.catalog.Catalog
import com.uaybalam.gaia.core.catalog.CatalogItem
import com.uaybalam.gaia.core.catalog.Kind
import com.uaybalam.gaia.core.config.EditorConfig
import com.uaybalam.gaia.core.config.LinkConfig
import com.uaybalam.gaia.core.editor.NudgeDir
import com.uaybalam.gaia.core.money.MoneyFormat
import com.uaybalam.gaia.core.money.Region
import com.uaybalam.gaia.core.plan.PlacedItem
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.plan.SiteFrame
import com.uaybalam.gaia.core.units.Units
import com.uaybalam.gaia.domain.RulesState
import com.uaybalam.gaia.ui.common.ThumbnailTile
import com.uaybalam.gaia.ui.common.clearanceText
import com.uaybalam.gaia.ui.common.statusColor
import com.uaybalam.gaia.ui.common.statusText
import com.uaybalam.gaia.ui.stage.garden.dock.PriceChip
import com.uaybalam.gaia.ui.theme.GaiaButtons
import com.uaybalam.gaia.ui.theme.GaiaType
import kotlin.math.roundToInt

/** What the Item pane's controls do. */
class ItemActions(
    val onBack: () -> Unit,
    val onClose: () -> Unit,
    val onBuy: (Int) -> Unit,
    val onRotate: (Double) -> Unit,
    val onDuplicate: () -> Unit,
    val onDelete: () -> Unit,
    val onNudge: (NudgeDir) -> Unit,
)

/**
 * The Item pane (UI-05, mockup 17): the item's picture, price and description, its facts, its status and clearance lines, its buy
 * links, and under them (the pane scrolls, D-52) the EDIT section: rotate, duplicate, delete and the nudge pad, whose ↑ is away
 * from the viewer in the 3D preview and up the 2D map (FR-40). Positions show in the site frame (FR-42), which is the plan frame
 * until a boundary exists. Back returns to Summary; close only deselects, so the Add or Shopping pane under it comes back.
 */
@Composable
fun ItemPane(
    item: PlacedItem,
    type: CatalogItem,
    thumb: ImageBitmap?,
    plan: Plan,
    catalog: Catalog,
    rules: RulesState,
    actions: ItemActions,
    modifier: Modifier = Modifier,
) {
    val region = plan.region
    val units = plan.units
    val psi0 = SiteFrame.psi0(plan.plot)
    val site = SiteFrame.toSite(item.position, psi0)
    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(UiConfig.PANE_GAP),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            RoundButton(R.drawable.ic_gaia_back, R.string.back_to_summary, actions.onBack)
            Text(
                text = stringResource(if (type.kind == Kind.PLANT) R.string.category_plant else R.string.category_structure),
                color = PicoTheme.colorScheme.labelSecondary,
                style = GaiaType.label,
                modifier = Modifier.weight(1f).padding(horizontal = UiConfig.HEADER_GAP),
            )
            RoundButton(R.drawable.ic_gaia_close, R.string.close_item, actions.onClose)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(UiConfig.PANE_ROW_GAP_WIDE)) {
            ThumbnailTile(type, thumb, UiConfig.PANE_TILE, UiConfig.PANE_TILE_CORNER, UiConfig.PANE_SWATCH)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(UiConfig.DOCK_PANEL_ROW_GAP),
            ) {
                Text(text = type.name, color = PicoTheme.colorScheme.labelPrimary, style = GaiaType.headline)
                PriceChip(MoneyFormat.format(type.price.inRegion(region), region))
                Text(text = type.desc, color = PicoTheme.colorScheme.labelSecondary, style = GaiaType.body)
            }
        }
        Column {
            Text(
                text =
                    stringResource(
                        R.string.footprint_fact,
                        Units.lengthBare(type.footprintW, units),
                        Units.length(type.footprintD, units),
                        Units.length(type.heightM, units),
                    ),
                color = PicoTheme.colorScheme.labelSecondary,
                style = GaiaType.caption,
            )
            Text(
                text =
                    stringResource(
                        R.string.position_fact,
                        Units.length(site.x, units),
                        Units.length(site.z, units),
                        SiteFrame.siteYaw(item.yawDeg, psi0).roundToInt() % FULL_TURN,
                    ),
                color = PicoTheme.colorScheme.labelSecondary,
                style = GaiaType.caption,
            )
        }
        LinesCard(item, plan, catalog, rules)
        if (LinkConfig.LINKS_ENABLED) {
            Text(text = stringResource(R.string.buy_this_item_caps), color = PicoTheme.colorScheme.labelSecondary, style = GaiaType.label)
            Column(verticalArrangement = Arrangement.spacedBy(UiConfig.BUY_ROW_GAP)) {
                type.links.forEachIndexed { index, link ->
                    BuyRow(link.shown, region, onClick = { actions.onBuy(index) })
                }
            }
            Text(text = stringResource(R.string.buy_disclaimer), color = PicoTheme.colorScheme.labelSecondary, style = GaiaType.caption)
        }
        CapsLabel(R.string.edit_caps)
        EditRow(actions)
        NudgePad(actions.onNudge)
    }
}

/** ⟲ 15°, ⟳ 15°, ⟳ 90°, Duplicate and Delete (UI-05). */
@Composable
private fun EditRow(actions: ItemActions) {
    Row(horizontalArrangement = Arrangement.spacedBy(UiConfig.EDIT_GAP)) {
        RoundButton(R.drawable.ic_gaia_rotate_left, R.string.rotate_ccw_15) { actions.onRotate(-EditorConfig.ROTATE_SMALL_DEG) }
        RoundButton(R.drawable.ic_gaia_rotate_right, R.string.rotate_cw_15) { actions.onRotate(EditorConfig.ROTATE_SMALL_DEG) }
        RoundButton(R.drawable.ic_gaia_rotate_90, R.string.rotate_cw_90) { actions.onRotate(EditorConfig.ROTATE_LARGE_DEG) }
        RoundButton(R.drawable.ic_gaia_duplicate, R.string.duplicate, actions.onDuplicate)
        IconButton(
            onClick = actions.onDelete,
            size = IconButtonDefaults.iconButtonSize(UiConfig.BUTTON_DP),
            colors = GaiaButtons.dangerIcon(),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_gaia_delete),
                contentDescription = stringResource(R.string.delete),
                modifier = Modifier.size(UiConfig.BUTTON_ICON),
            )
        }
    }
}

/** ↑ ← → ↓, relative to the view (FR-40). */
@Composable
private fun NudgePad(onNudge: (NudgeDir) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(UiConfig.EDIT_GAP)) {
        Row(horizontalArrangement = Arrangement.spacedBy(UiConfig.EDIT_GAP)) {
            Spacer(Modifier.size(UiConfig.BUTTON_DP))
            NudgeButton(R.drawable.ic_gaia_arrow_up, R.string.nudge_forward) { onNudge(NudgeDir.FORWARD) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(UiConfig.EDIT_GAP)) {
            NudgeButton(R.drawable.ic_gaia_arrow_left, R.string.nudge_left) { onNudge(NudgeDir.LEFT) }
            Spacer(Modifier.size(UiConfig.BUTTON_DP))
            NudgeButton(R.drawable.ic_gaia_arrow_right, R.string.nudge_right) { onNudge(NudgeDir.RIGHT) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(UiConfig.EDIT_GAP)) {
            Spacer(Modifier.size(UiConfig.BUTTON_DP))
            NudgeButton(R.drawable.ic_gaia_arrow_down, R.string.nudge_back) { onNudge(NudgeDir.BACK) }
        }
    }
}

@Composable
private fun NudgeButton(icon: Int, description: Int, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        size = IconButtonDefaults.iconButtonSize(UiConfig.BUTTON_DP),
        shape = RoundedCornerShape(UiConfig.NUDGE_CORNER),
        colors = GaiaButtons.nudgeIcon(),
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = stringResource(description),
            modifier = Modifier.size(UiConfig.BUTTON_ICON),
        )
    }
}

/** The status line, when there is one, and the clearance lines, nearest first, in one card (UI-05). */
@Composable
private fun LinesCard(item: PlacedItem, plan: Plan, catalog: Catalog, rules: RulesState) {
    val status = rules.result.status(item.uid)
    val statusLine = statusText(status, plan, catalog)
    val lines = if (rules.clearanceUid == item.uid) rules.clearances else emptyList()
    if (statusLine == null && lines.isEmpty()) return
    Column(
        modifier =
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(UiConfig.ITEM_CARD_CORNER))
                .background(VisualConfig.paneRowFill)
                .padding(UiConfig.ITEM_CARD_PADDING),
        verticalArrangement = Arrangement.spacedBy(UiConfig.ROW_GAP),
    ) {
        statusLine?.let { Text(text = it, color = statusColor(status), style = GaiaType.body, fontWeight = FontWeight.Bold) }
        for (line in lines) {
            Text(text = clearanceText(line, plan, catalog), color = PicoTheme.colorScheme.labelSecondary, style = GaiaType.body)
        }
    }
}

@Composable
private fun BuyRow(label: String, region: Region, onClick: () -> Unit) {
    ListItem(
        modifier =
            Modifier.fillMaxWidth()
                .height(UiConfig.BUTTON_DP)
                .clip(RoundedCornerShape(UiConfig.TILE_CORNER))
                .spatialHoverEffect()
                .clickable(onClick = onClick),
        colors = ListItemDefaults.listItemColors(backgroundColor = VisualConfig.secondaryButton),
        headlineContent = {
            Text(text = label, color = PicoTheme.colorScheme.labelPrimary, style = GaiaType.body, fontWeight = FontWeight.Bold, maxLines = 1)
        },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = region.shortLabel, color = PicoTheme.colorScheme.labelSecondary, style = GaiaType.caption, fontWeight = FontWeight.ExtraBold)
                Icon(
                    painter = painterResource(R.drawable.ic_gaia_external),
                    contentDescription = null,
                    tint = PicoTheme.colorScheme.labelSecondary,
                    modifier = Modifier.size(UiConfig.BUY_ICON),
                )
            }
        },
    )
}

private const val FULL_TURN = 360
