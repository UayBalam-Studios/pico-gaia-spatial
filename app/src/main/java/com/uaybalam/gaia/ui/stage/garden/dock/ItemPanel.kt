package com.uaybalam.gaia.ui.stage.garden.dock

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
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
import com.uaybalam.gaia.core.catalog.CatalogItem
import com.uaybalam.gaia.core.config.EditorConfig
import com.uaybalam.gaia.core.config.LinkConfig
import com.uaybalam.gaia.core.editor.NudgeDir
import com.uaybalam.gaia.core.money.MoneyFormat
import com.uaybalam.gaia.core.money.Region
import com.uaybalam.gaia.core.units.UnitSystem
import com.uaybalam.gaia.core.units.Units
import com.uaybalam.gaia.ui.common.ThumbnailTile
import com.uaybalam.gaia.ui.theme.GaiaButtons
import com.uaybalam.gaia.ui.theme.GaiaType
import kotlinx.coroutines.delay

/** What the Item panel's buttons do. */
class ItemActions(
    val onMove: () -> Unit,
    val onBringHere: () -> Unit,
    val onDuplicate: () -> Unit,
    val onRotate: (Double) -> Unit,
    val onRaise: (Boolean) -> Unit,
    val onDelete: () -> Unit,
    val onNudge: (NudgeDir) -> Unit,
    val onSquare: () -> Unit,
    val onBuy: () -> Unit,
)

/**
 * The dock's Item panel with an item selected (UI-17): its facts, its status and clearance lines, the action grid, the nudge
 * pad with Square to edge, and the two-tap buy row. Move shows on while MOVING, and pressing it again cancels.
 */
@Composable
fun ItemPanel(
    type: CatalogItem,
    thumb: ImageBitmap?,
    region: Region,
    units: UnitSystem,
    moving: Boolean,
    canBringHere: Boolean,
    status: String?,
    statusColor: Color,
    clearances: List<String>,
    canSquare: Boolean,
    actions: ItemActions,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(UiConfig.DOCK_PANEL_ROW_GAP),
    ) {
        ItemHeader(type, thumb, region, units)
        Lines(status, statusColor, clearances)
        Row(Modifier.height(UiConfig.DOCK_ACTIONS)) {
            ActionGrid(moving, canBringHere, actions)
            Spacer(Modifier.width(UiConfig.DOCK_NUDGE_GAP))
            Column(verticalArrangement = Arrangement.spacedBy(UiConfig.DOCK_ACTION_GAP)) {
                NudgePad(actions.onNudge)
                if (canSquare) SquareButton(actions.onSquare)
            }
        }
        if (LinkConfig.LINKS_ENABLED) BuyRow(region, actions.onBuy)
    }
}

@Composable
private fun ItemHeader(type: CatalogItem, thumb: ImageBitmap?, region: Region, units: UnitSystem) {
    Row(
        modifier = Modifier.fillMaxWidth().height(UiConfig.DOCK_ITEM_HEADER),
        horizontalArrangement = Arrangement.spacedBy(UiConfig.DOCK_PANEL_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ThumbnailTile(type, thumb, UiConfig.DOCK_ITEM_TILE, UiConfig.DOCK_TILE_CORNER, UiConfig.DOCK_ITEM_SWATCH)
        Column(verticalArrangement = Arrangement.spacedBy(UiConfig.DOCK_PANEL_ROW_GAP)) {
            Text(text = type.name, color = PicoTheme.colorScheme.labelPrimary, style = GaiaType.headline, maxLines = 1)
            Row(
                horizontalArrangement = Arrangement.spacedBy(UiConfig.HEADER_GAP),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PriceChip(MoneyFormat.format(type.price.inRegion(region), region))
                Text(
                    text =
                        stringResource(
                            R.string.size_fact,
                            Units.lengthBare(type.footprintW, units),
                            Units.length(type.footprintD, units),
                            Units.length(type.heightM, units),
                        ),
                    color = PicoTheme.colorScheme.labelSecondary,
                    style = GaiaType.body,
                    maxLines = 1,
                )
            }
        }
    }
}

/** The status line, when there is one, and up to three clearance lines, nearest first (UI-17). */
@Composable
private fun Lines(status: String?, statusColor: Color, clearances: List<String>) {
    if (status == null && clearances.isEmpty()) return
    Column {
        status?.let { Text(text = it, color = statusColor, style = GaiaType.body, fontWeight = FontWeight.Bold, maxLines = 1) }
        clearances.forEach { line ->
            Row(
                modifier = Modifier.height(UiConfig.DOCK_CLEARANCE_LINE),
                horizontalArrangement = Arrangement.spacedBy(UiConfig.DOCK_PANEL_ROW_GAP),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DashGlyph()
                Text(text = line, color = PicoTheme.colorScheme.labelPrimary, style = GaiaType.body, maxLines = 1)
            }
        }
    }
}

/** The short dashed line that leads a clearance line (UI-17). */
@Composable
private fun DashGlyph() {
    val color = PicoTheme.colorScheme.labelSecondary
    Canvas(Modifier.size(UiConfig.DOCK_DASH_GLYPH_W, UiConfig.DOCK_DASH_GLYPH_H)) {
        val on = UiConfig.DOCK_DASH_ON.toPx()
        drawRect(color, size = Size(on, size.height))
        drawRect(color, topLeft = Offset(size.width - on, 0f), size = Size(on, size.height))
    }
}

@Composable
private fun SquareButton(onClick: () -> Unit) {
    Button(
        onClick = onClick,
        size = ButtonDefaults.buttonSize(width = UiConfig.DOCK_SQUARE_W, height = UiConfig.DOCK_SQUARE_H),
        shape = CircleShape,
        colors = GaiaButtons.row(),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(UiConfig.BUTTON_ICON_GAP),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_gaia_square_edge),
                contentDescription = null,
                modifier = Modifier.size(UiConfig.DOCK_SQUARE_ICON),
            )
            Text(text = stringResource(R.string.square_to_edge), maxLines = 1)
        }
    }
}

/** The price chip "Est. $1,100 MXN": the accent on accent 16% (UI-05, UI-17). */
@Composable
fun PriceChip(price: String, modifier: Modifier = Modifier) {
    Text(
        text = stringResource(R.string.est_price, price),
        color = VisualConfig.accent,
        style = GaiaType.body,
        maxLines = 1,
        modifier =
            modifier.clip(RoundedCornerShape(UiConfig.DOCK_CHIP_CORNER))
                .background(VisualConfig.accentChipFill)
                .padding(horizontal = UiConfig.DOCK_PRICE_PADDING_H, vertical = UiConfig.DOCK_PRICE_PADDING_V),
    )
}

@Composable
private fun ActionGrid(moving: Boolean, canBringHere: Boolean, actions: ItemActions) {
    Column(verticalArrangement = Arrangement.spacedBy(UiConfig.DOCK_ACTION_GAP)) {
        Row(horizontalArrangement = Arrangement.spacedBy(UiConfig.DOCK_ACTION_GAP)) {
            ActionCell(R.drawable.ic_gaia_move, R.string.move, R.string.move, selected = moving, onClick = actions.onMove)
            ActionCell(R.drawable.ic_gaia_bring_here, R.string.bring_here, R.string.bring_here, enabled = canBringHere, onClick = actions.onBringHere)
            ActionCell(R.drawable.ic_gaia_duplicate, R.string.duplicate, R.string.duplicate, onClick = actions.onDuplicate)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(UiConfig.DOCK_ACTION_GAP)) {
            ActionCell(R.drawable.ic_gaia_rotate_left, R.string.cap_rot_left, R.string.rotate_ccw_15, onClick = { actions.onRotate(-ROTATE_SMALL) })
            ActionCell(R.drawable.ic_gaia_rotate_right, R.string.cap_rot_right, R.string.rotate_cw_15, onClick = { actions.onRotate(ROTATE_SMALL) })
            ActionCell(R.drawable.ic_gaia_rotate_90, R.string.cap_rot_90, R.string.rotate_cw_90, onClick = { actions.onRotate(ROTATE_LARGE) })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(UiConfig.DOCK_ACTION_GAP)) {
            ActionCell(R.drawable.ic_gaia_raise, R.string.raise, R.string.raise, onClick = { actions.onRaise(true) })
            ActionCell(R.drawable.ic_gaia_lower, R.string.lower, R.string.lower, onClick = { actions.onRaise(false) })
            ActionCell(R.drawable.ic_gaia_delete, R.string.delete, R.string.delete, danger = true, onClick = actions.onDelete)
        }
    }
}

@Composable
private fun ActionCell(
    icon: Int,
    caption: Int,
    description: Int,
    onClick: () -> Unit,
    enabled: Boolean = true,
    selected: Boolean = false,
    danger: Boolean = false,
) {
    Column(
        modifier = Modifier.width(UiConfig.DOCK_ACTION_CELL_W).height(UiConfig.DOCK_ACTION_CELL_H),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        IconButton(
            onClick = onClick,
            enabled = enabled,
            size = IconButtonDefaults.iconButtonSize(UiConfig.DOCK_BUTTON_DP),
            colors = if (danger) GaiaButtons.dangerIcon() else GaiaButtons.roundIcon(selected = selected),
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

@Composable
private fun NudgePad(onNudge: (NudgeDir) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(UiConfig.DOCK_ACTION_GAP)) {
        Row(horizontalArrangement = Arrangement.spacedBy(UiConfig.DOCK_ACTION_GAP)) {
            Box(Modifier.size(UiConfig.DOCK_NUDGE_CELL)) {
                Text(text = stringResource(R.string.nudge_caption), color = PicoTheme.colorScheme.labelSecondary, style = GaiaType.caption)
            }
            NudgeButton(R.drawable.ic_gaia_arrow_up, R.string.nudge_forward) { onNudge(NudgeDir.FORWARD) }
            Spacer(Modifier.size(UiConfig.DOCK_NUDGE_CELL))
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(UiConfig.DOCK_ACTION_GAP),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NudgeButton(R.drawable.ic_gaia_arrow_left, R.string.nudge_left) { onNudge(NudgeDir.LEFT) }
            Box(Modifier.size(UiConfig.DOCK_NUDGE_CELL), contentAlignment = Alignment.Center) {
                Box(
                    Modifier.size(UiConfig.DOCK_NUDGE_RING)
                        .clip(RoundedCornerShape(UiConfig.DOCK_NUDGE_RING_CORNER))
                        .background(VisualConfig.nudgeRing),
                )
            }
            NudgeButton(R.drawable.ic_gaia_arrow_right, R.string.nudge_right) { onNudge(NudgeDir.RIGHT) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(UiConfig.DOCK_ACTION_GAP)) {
            Spacer(Modifier.size(UiConfig.DOCK_NUDGE_CELL))
            NudgeButton(R.drawable.ic_gaia_arrow_down, R.string.nudge_back) { onNudge(NudgeDir.BACK) }
            Spacer(Modifier.size(UiConfig.DOCK_NUDGE_CELL))
        }
    }
}

@Composable
private fun NudgeButton(icon: Int, description: Int, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        size = IconButtonDefaults.iconButtonSize(UiConfig.DOCK_NUDGE_CELL),
        shape = RoundedCornerShape(UiConfig.DOCK_NUDGE_CORNER),
        colors = GaiaButtons.nudgeIcon(),
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = stringResource(description),
            modifier = Modifier.size(UiConfig.DOCK_ICON),
        )
    }
}

/** FR-13: the first tap arms it, and a second within `CONFIRM_ARM_MS` leaves the garden and opens Amazon. */
@Composable
private fun BuyRow(region: Region, onBuy: () -> Unit) {
    var armed by remember { mutableStateOf(false) }
    LaunchedEffect(armed) {
        if (armed) {
            delay(EditorConfig.CONFIRM_ARM_MS)
            armed = false
        }
    }
    Button(
        onClick = {
            if (armed) {
                armed = false
                onBuy()
            } else {
                armed = true
            }
        },
        modifier = Modifier.fillMaxWidth(),
        size = ButtonDefaults.buttonSize(height = UiConfig.DOCK_ROW_DP),
        shape = CircleShape,
        colors = GaiaButtons.row(),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(UiConfig.BUTTON_ICON_GAP),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = if (armed) stringResource(R.string.tap_again_buy) else stringResource(R.string.buy_on, region.shortLabel))
            Icon(
                painter = painterResource(R.drawable.ic_gaia_external),
                contentDescription = null,
                modifier = Modifier.size(UiConfig.BUTTON_ICON),
            )
        }
    }
}

private const val ROTATE_SMALL = 15.0
private const val ROTATE_LARGE = 90.0
