package com.uaybalam.gaia.ui.stage.garden.picker

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.IconButton
import com.pico.spatial.ui.design.IconButtonDefaults
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect
import com.pico.spatial.ui.foundation.material.backgroundMaterial
import com.pico.spatial.ui.platform.Material
import com.uaybalam.gaia.R
import com.uaybalam.gaia.config.UiConfig
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.core.catalog.CatalogItem
import com.uaybalam.gaia.core.config.PickConfig
import com.uaybalam.gaia.domain.PickAction
import com.uaybalam.gaia.ui.stage.garden.GardenViewModel
import com.uaybalam.gaia.ui.theme.GaiaButtons
import com.uaybalam.gaia.ui.theme.GaiaType

/**
 * The item picker (headset feedback, 2026-11-27): a tap in the garden lists the items around where it landed, nearest first, so the
 * user can choose one of several that overlap. Each row selects its item; Move moves it to the next tap on the ground, and Remove
 * deletes it (one undo step) without going back to the dock. Laid out at the dock's scale, from the top of its panel down; the
 * panel's empty part below the rows takes no pinches. `ItemPickerPlacer` places and hides the panel.
 */
@Composable
fun ItemPickerPanel(viewModel: GardenViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val thumbs by viewModel.thumbs.collectAsStateWithLifecycle()
    val uids = state.pickerUids ?: return
    val catalog = state.catalog ?: return
    BoxWithConstraints(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val outer = LocalDensity.current
        val scale = maxWidth.value / PickConfig.W_DP
        CompositionLocalProvider(LocalDensity provides Density(outer.density * scale, outer.fontScale)) {
            Column(
                modifier =
                    Modifier.requiredWidth(UiConfig.PICKER_WIDTH)
                        .clip(RoundedCornerShape(UiConfig.PICKER_CORNER))
                        .backgroundMaterial(enable = true, style = Material.Regular)
                        .padding(UiConfig.PICKER_PADDING),
                verticalArrangement = Arrangement.spacedBy(UiConfig.PICKER_ROW_GAP),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().height(UiConfig.PICKER_HEADER),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(if (uids.size > 1) R.string.picker_title_many else R.string.picker_title_one),
                        color = PicoTheme.colorScheme.labelPrimary,
                        style = GaiaType.title,
                        maxLines = 1,
                        modifier = Modifier.weight(1f),
                    )
                    RowIcon(R.drawable.ic_gaia_close, R.string.close) { viewModel.onPickAction(PickAction.CLOSE, null) }
                }
                for (uid in uids) {
                    val item = state.plan.item(uid) ?: continue
                    val type = catalog[item.typeId] ?: continue
                    PickerRow(
                        type = type,
                        thumb = thumbs[type.id],
                        selected = state.editor.selectedUid == uid,
                        onSelect = { viewModel.onPickAction(PickAction.SELECT, uid) },
                        onMove = { viewModel.onPickAction(PickAction.MOVE, uid) },
                        onRemove = { viewModel.onPickAction(PickAction.REMOVE, uid) },
                    )
                }
            }
        }
    }
}

/** One item: its picture and name, which select it, then Move and Remove. The selected one is ringed in the selection yellow. */
@Composable
private fun PickerRow(
    type: CatalogItem,
    thumb: ImageBitmap?,
    selected: Boolean,
    onSelect: () -> Unit,
    onMove: () -> Unit,
    onRemove: () -> Unit,
) {
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .height(UiConfig.PICKER_ROW)
                .clip(RoundedCornerShape(UiConfig.PICKER_ROW_CORNER))
                .background(if (selected) VisualConfig.selectedButton else VisualConfig.rowFill)
                .padding(horizontal = UiConfig.PICKER_PADDING),
        horizontalArrangement = Arrangement.spacedBy(UiConfig.PICKER_ROW_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier =
                Modifier.weight(1f)
                    .height(UiConfig.PICKER_ROW)
                    .clip(RoundedCornerShape(UiConfig.PICKER_ROW_CORNER))
                    .spatialHoverEffect()
                    .clickable(onClick = onSelect),
            horizontalArrangement = Arrangement.spacedBy(UiConfig.PICKER_ROW_GAP),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier =
                    Modifier.size(UiConfig.PICKER_THUMB)
                        .clip(RoundedCornerShape(UiConfig.DOCK_TILE_CORNER))
                        .background(if (selected) VisualConfig.selection else Color.Transparent)
                        .padding(UiConfig.PICKER_RING)
                        .clip(RoundedCornerShape(UiConfig.DOCK_TILE_CORNER))
                        .background(VisualConfig.tile),
                contentAlignment = Alignment.Center,
            ) {
                if (thumb != null) {
                    Image(bitmap = thumb, contentDescription = null, modifier = Modifier.fillMaxSize())
                } else {
                    Box(Modifier.size(UiConfig.DOCK_SWATCH).clip(CircleShape).background(VisualConfig.swatch(type.swatch)))
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = type.name,
                    color = PicoTheme.colorScheme.labelPrimary,
                    style = GaiaType.body,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (selected) {
                    Text(text = stringResource(R.string.picker_selected), color = VisualConfig.selection, style = GaiaType.caption, maxLines = 1)
                }
            }
        }
        RowIcon(R.drawable.ic_gaia_move, R.string.move, onClick = onMove)
        RowIcon(R.drawable.ic_gaia_delete, R.string.picker_remove, danger = true, onClick = onRemove)
    }
}

@Composable
private fun RowIcon(icon: Int, description: Int, danger: Boolean = false, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        size = IconButtonDefaults.iconButtonSize(UiConfig.DOCK_BUTTON_DP),
        colors = if (danger) GaiaButtons.dangerIconSolid() else GaiaButtons.roundIcon(),
    ) {
        Icon(painter = painterResource(icon), contentDescription = stringResource(description), modifier = Modifier.size(UiConfig.DOCK_ICON))
    }
}
