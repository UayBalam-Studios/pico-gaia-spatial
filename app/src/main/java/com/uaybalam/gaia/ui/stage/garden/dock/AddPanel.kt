package com.uaybalam.gaia.ui.stage.garden.dock

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Switch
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
import com.uaybalam.gaia.ui.theme.GaiaButtons
import com.uaybalam.gaia.ui.theme.GaiaType

/**
 * The dock's Add panel (UI-16): the catalog as a 4-column grid over a fixed bottom area. Cards wait while the catalog loads
 * and at 200 items. The armed card's ring is drawn on its canvas: it's how you see what's armed, so it stays, unlike the
 * mockups' decorative 1 dp borders, which the design-style verifier's rule R10 rejects.
 */
@Composable
fun AddPanel(
    catalog: Catalog?,
    catalogFailed: Boolean,
    region: Region,
    armedType: String?,
    keepPlacing: Boolean,
    canPlaceHere: Boolean,
    atLimit: Boolean,
    thumbs: Map<String, ImageBitmap>,
    onArm: (String) -> Unit,
    onPlaceHere: () -> Unit,
    onKeepPlacing: (Boolean) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxHeight()) {
        when {
            catalog != null ->
                CatalogGrid(catalog, region, armedType, enabled = !atLimit, thumbs, onArm, Modifier.weight(1f))
            catalogFailed ->
                Text(
                    text = stringResource(R.string.catalog_failed),
                    color = PicoTheme.colorScheme.labelPrimary,
                    style = GaiaType.body,
                    modifier = Modifier.weight(1f),
                )
            else ->
                Text(
                    text = stringResource(R.string.loading),
                    color = PicoTheme.colorScheme.labelSecondary,
                    style = GaiaType.body,
                    modifier = Modifier.weight(1f),
                )
        }
        Spacer(Modifier.height(UiConfig.DOCK_PANEL_ROW_GAP))
        AddControls(armedType != null, keepPlacing, canPlaceHere, onPlaceHere, onKeepPlacing, onCancel)
    }
}

@Composable
private fun CatalogGrid(
    catalog: Catalog,
    region: Region,
    armedType: String?,
    enabled: Boolean,
    thumbs: Map<String, ImageBitmap>,
    onArm: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(COLUMNS),
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(UiConfig.DOCK_CARD_GAP),
        verticalArrangement = Arrangement.spacedBy(UiConfig.DOCK_CARD_GAP),
    ) {
        section(R.string.group_plants, catalog.inGroup(Group.PLANTS), region, armedType, enabled, thumbs, onArm)
        section(R.string.group_structures, catalog.inGroup(Group.STRUCTURES), region, armedType, enabled, thumbs, onArm)
    }
}

private fun androidx.compose.foundation.lazy.grid.LazyGridScope.section(
    title: Int,
    items: List<CatalogItem>,
    region: Region,
    armedType: String?,
    enabled: Boolean,
    thumbs: Map<String, ImageBitmap>,
    onArm: (String) -> Unit,
) {
    item(span = { GridItemSpan(maxLineSpan) }) {
        Text(text = stringResource(title), color = PicoTheme.colorScheme.labelSecondary, style = GaiaType.label)
    }
    items(items, key = { it.id }) { item ->
        CatalogCard(item, thumbs[item.id], region, armed = item.id == armedType, enabled = enabled, onClick = { onArm(item.id) })
    }
}

@Composable
private fun CatalogCard(item: CatalogItem, thumb: ImageBitmap?, region: Region, armed: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val price = stringResource(R.string.est_price_short, MoneyFormat.short(item.price.inRegion(region), region))
    val description = stringResource(R.string.card_cd, item.name, price)
    val shape = RoundedCornerShape(UiConfig.DOCK_CARD_CORNER)
    Column(
        modifier =
            Modifier.size(UiConfig.DOCK_CARD)
                .alpha(if (enabled) 1f else UiConfig.DISABLED_ALPHA)
                .clip(shape)
                .spatialHoverEffect()
                .clickable(enabled = enabled, onClick = onClick)
                .semantics { contentDescription = description }
                .background(if (armed) VisualConfig.armedFill else VisualConfig.cardFill)
                .drawWithContent {
                    drawContent()
                    if (armed) {
                        val radius = UiConfig.DOCK_CARD_CORNER.toPx()
                        drawRoundRect(
                            color = VisualConfig.white,
                            cornerRadius = CornerRadius(radius, radius),
                            style = Stroke(UiConfig.DOCK_CARD_RING.toPx()),
                        )
                    }
                }
                .padding(UiConfig.DOCK_CARD_PADDING),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ThumbnailTile(item, thumb, UiConfig.DOCK_TILE, UiConfig.DOCK_TILE_CORNER, UiConfig.DOCK_SWATCH)
        Text(
            text = item.name,
            color = PicoTheme.colorScheme.labelPrimary,
            style = GaiaType.caption,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(text = price, color = VisualConfig.accent, style = GaiaType.caption, fontWeight = FontWeight.ExtraBold, maxLines = 1)
    }
}

@Composable
private fun AddControls(
    armed: Boolean,
    keepPlacing: Boolean,
    canPlaceHere: Boolean,
    onPlaceHere: () -> Unit,
    onKeepPlacing: (Boolean) -> Unit,
    onCancel: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().height(UiConfig.DOCK_ADD_BOTTOM)) {
        Text(
            text = stringResource(if (armed) R.string.add_hint else R.string.empty_add),
            color = PicoTheme.colorScheme.labelSecondary,
            style = GaiaType.caption,
            maxLines = 1,
        )
        Spacer(Modifier.weight(1f))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(UiConfig.DOCK_PANEL_ROW_GAP),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Without a head pose, Place here is hidden (FR-30).
            if (canPlaceHere) {
                Button(
                    onClick = onPlaceHere,
                    enabled = armed,
                    size = ButtonDefaults.buttonSize(height = UiConfig.DOCK_BUTTON_DP),
                    shape = GaiaButtons.pill,
                    colors = if (armed) GaiaButtons.primary() else GaiaButtons.secondary(),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(UiConfig.BUTTON_ICON_GAP),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_gaia_place_here),
                            contentDescription = null,
                            modifier = Modifier.size(UiConfig.BUTTON_ICON),
                        )
                        Text(text = stringResource(R.string.place_here))
                    }
                }
            }
            Row(
                modifier =
                    Modifier.width(UiConfig.DOCK_KEEP_WIDTH)
                        .height(UiConfig.DOCK_BUTTON_DP)
                        .clip(RoundedCornerShape(UiConfig.DOCK_BUTTON_DP))
                        .background(VisualConfig.rowFill)
                        .padding(horizontal = UiConfig.DOCK_KEEP_PADDING),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.keep_placing),
                    color = PicoTheme.colorScheme.labelPrimary,
                    style = GaiaType.caption,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                )
                GaiaSwitch(checked = keepPlacing, onCheckedChange = onKeepPlacing)
            }
            Spacer(Modifier.weight(1f))
            Button(
                onClick = onCancel,
                enabled = armed,
                size = ButtonDefaults.buttonSize(height = UiConfig.DOCK_BUTTON_DP),
                shape = GaiaButtons.pill,
                colors = GaiaButtons.secondary(),
            ) {
                Text(text = stringResource(R.string.cancel))
            }
        }
    }
}

/** A switch with the mockups' green "on" (UI-23). */
@Composable
fun GaiaSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        colors = GaiaButtons.switchColors(),
    )
}

private const val COLUMNS = 4
