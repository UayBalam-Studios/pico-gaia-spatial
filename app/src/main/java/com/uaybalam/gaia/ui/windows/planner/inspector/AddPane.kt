package com.uaybalam.gaia.ui.windows.planner.inspector

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.IconButton
import com.pico.spatial.ui.design.IconButtonDefaults
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect
import com.uaybalam.gaia.R
import com.uaybalam.gaia.config.UiConfig
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.core.catalog.Catalog
import com.uaybalam.gaia.core.catalog.CatalogItem
import com.uaybalam.gaia.core.catalog.Group
import com.uaybalam.gaia.core.money.MoneyFormat
import com.uaybalam.gaia.core.money.Region
import com.uaybalam.gaia.ui.common.ThumbnailTile
import com.uaybalam.gaia.ui.stage.garden.dock.GaiaSwitch
import com.uaybalam.gaia.ui.theme.GaiaButtons
import com.uaybalam.gaia.ui.theme.GaiaType

/** What the Add pane's controls do. */
class AddActions(
    val onBack: () -> Unit,
    val onArm: (String) -> Unit,
    val onPlaceCenter: (String) -> Unit,
    val onKeepPlacing: (Boolean) -> Unit,
    val onCancel: () -> Unit,
)

/**
 * The Add pane (UI-10): the catalog in groups, one 96 dp card per type. Pinching a card's body arms it for the main area, where a
 * pinch on the soil places it; "+" places it at the free spot nearest the view's center (FR-40). While a card is armed, Keep placing
 * and Cancel show at the bottom. No mockup draws this pane, so its rows follow the Shopping pane's (mockup 18) with the dock cards'
 * content (mockup 03); the armed card's ring is drawn on its canvas, as on the dock. The price is in the app's accent: 6.1.9's
 * PicoTheme color scheme has no accent role.
 */
@Composable
fun AddPane(
    catalog: Catalog?,
    region: Region,
    armedType: String?,
    keepPlacing: Boolean,
    atLimit: Boolean,
    thumbs: Map<String, ImageBitmap>,
    actions: AddActions,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().fillMaxHeight(),
        verticalArrangement = Arrangement.spacedBy(UiConfig.PANE_GAP),
    ) {
        PaneTitle(R.string.add_items, actions.onBack)
        if (catalog == null) {
            Text(
                text = stringResource(R.string.loading),
                color = PicoTheme.colorScheme.labelSecondary,
                style = GaiaType.body,
                modifier = Modifier.weight(1f),
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(UiConfig.TILE_GAP),
            ) {
                group(R.string.group_plants, catalog.inGroup(Group.PLANTS), region, armedType, !atLimit, thumbs, actions)
                group(R.string.group_structures, catalog.inGroup(Group.STRUCTURES), region, armedType, !atLimit, thumbs, actions)
            }
        }
        if (armedType != null) ArmedControls(keepPlacing, actions)
    }
}

private fun LazyListScope.group(
    title: Int,
    types: List<CatalogItem>,
    region: Region,
    armedType: String?,
    enabled: Boolean,
    thumbs: Map<String, ImageBitmap>,
    actions: AddActions,
) {
    item(key = title) { CapsLabel(title) }
    items(types, key = { it.id }) { type ->
        AddCard(type, thumbs[type.id], region, armed = type.id == armedType, enabled = enabled, actions)
    }
}

@Composable
private fun AddCard(type: CatalogItem, thumb: ImageBitmap?, region: Region, armed: Boolean, enabled: Boolean, actions: AddActions) {
    val shape = RoundedCornerShape(UiConfig.ADD_CARD_CORNER)
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .height(UiConfig.ADD_CARD)
                .alpha(if (enabled) 1f else UiConfig.DISABLED_ALPHA)
                .clip(shape)
                .spatialHoverEffect()
                .clickable(enabled = enabled) { actions.onArm(type.id) }
                .background(if (armed) VisualConfig.armedFill else VisualConfig.paneRowFill)
                .drawWithContent {
                    drawContent()
                    if (armed) {
                        val radius = UiConfig.ADD_CARD_CORNER.toPx()
                        drawRoundRect(
                            color = VisualConfig.white,
                            cornerRadius = CornerRadius(radius, radius),
                            style = Stroke(UiConfig.ADD_CARD_RING.toPx()),
                        )
                    }
                }
                .padding(UiConfig.ADD_CARD_PADDING),
        horizontalArrangement = Arrangement.spacedBy(UiConfig.ADD_CARD_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ThumbnailTile(type, thumb, UiConfig.ADD_TILE, UiConfig.ADD_TILE_CORNER, UiConfig.ADD_SWATCH)
        Column(Modifier.weight(1f)) {
            Text(
                text = type.name,
                color = PicoTheme.colorScheme.labelPrimary,
                style = GaiaType.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = type.note,
                color = PicoTheme.colorScheme.labelSecondary,
                style = GaiaType.caption,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(R.string.est_price, MoneyFormat.format(type.price.inRegion(region), region)),
                color = VisualConfig.accent,
                style = GaiaType.label,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
            )
        }
        IconButton(
            onClick = { actions.onPlaceCenter(type.id) },
            enabled = enabled,
            size = IconButtonDefaults.iconButtonSize(UiConfig.BUTTON_DP),
            colors = GaiaButtons.roundIcon(),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_gaia_add),
                contentDescription = stringResource(R.string.add_at_center),
                modifier = Modifier.size(UiConfig.BUTTON_ICON),
            )
        }
    }
}

/** Keep placing and Cancel while a card is armed (UI-10). */
@Composable
private fun ArmedControls(keepPlacing: Boolean, actions: AddActions) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(UiConfig.TILE_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier =
                Modifier.weight(1f)
                    .height(UiConfig.BUTTON_DP)
                    .clip(RoundedCornerShape(UiConfig.BUTTON_DP))
                    .background(VisualConfig.rowFill)
                    .padding(horizontal = UiConfig.ADD_KEEP_PADDING),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.keep_placing),
                color = PicoTheme.colorScheme.labelPrimary,
                style = GaiaType.body,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
                maxLines = 1,
            )
            GaiaSwitch(checked = keepPlacing, onCheckedChange = actions.onKeepPlacing)
        }
        Button(
            onClick = actions.onCancel,
            size = ButtonDefaults.buttonSize(height = UiConfig.BUTTON_DP),
            shape = GaiaButtons.pill,
            colors = GaiaButtons.secondary(),
        ) {
            Text(text = stringResource(R.string.cancel))
        }
    }
}
