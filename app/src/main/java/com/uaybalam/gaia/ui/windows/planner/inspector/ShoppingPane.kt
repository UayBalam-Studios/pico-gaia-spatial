package com.uaybalam.gaia.ui.windows.planner.inspector

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.uaybalam.gaia.R
import com.uaybalam.gaia.config.UiConfig
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.core.catalog.Catalog
import com.uaybalam.gaia.core.catalog.CatalogItem
import com.uaybalam.gaia.core.config.LinkConfig
import com.uaybalam.gaia.core.money.MoneyFormat
import com.uaybalam.gaia.core.money.Region
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.shop.ShoppingList
import com.uaybalam.gaia.core.shop.ShoppingRow
import com.uaybalam.gaia.ui.common.ThumbnailTile
import com.uaybalam.gaia.ui.common.storeName
import com.uaybalam.gaia.ui.theme.GaiaButtons
import com.uaybalam.gaia.ui.theme.GaiaType

/**
 * The Shopping pane (UI-09, mockup 18): one row per type in catalog order with its count, estimated subtotal and a button that
 * opens the type's first Amazon search (FR-38), then the total and the note. The rows scroll; the total stays at the bottom.
 */
@Composable
fun ShoppingPane(
    plan: Plan,
    catalog: Catalog?,
    thumbs: Map<String, ImageBitmap>,
    onBack: () -> Unit,
    onOpenLink: (CatalogItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val list = remember(plan.items, plan.region, catalog) { catalog?.let { ShoppingList.of(plan, it) } }
    Column(
        modifier = modifier.fillMaxWidth().fillMaxHeight(),
        verticalArrangement = Arrangement.spacedBy(UiConfig.PANE_GAP),
    ) {
        PaneTitle(R.string.shopping_title, onBack)
        if (list == null) {
            Text(
                text = stringResource(R.string.loading),
                color = PicoTheme.colorScheme.labelSecondary,
                style = GaiaType.body,
                modifier = Modifier.weight(1f),
            )
            return@Column
        }
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(UiConfig.SHOP_ROWS_GAP),
        ) {
            items(list.rows, key = { it.type.id }) { row -> ShopRow(row, thumbs[row.type.id], list.region, onOpenLink) }
        }
        Box(Modifier.fillMaxWidth().height(UiConfig.SHOP_RULE).background(VisualConfig.headerDivider))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.total),
                color = PicoTheme.colorScheme.labelPrimary,
                style = GaiaType.title,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(R.string.est_price, MoneyFormat.format(list.total, list.region)),
                color = VisualConfig.accent,
                style = GaiaType.title,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
            )
        }
        Text(
            text = stringResource(R.string.shopping_note, list.region.currency.name, storeName(list.region)),
            color = PicoTheme.colorScheme.labelSecondary,
            style = GaiaType.caption,
        )
    }
}

@Composable
private fun ShopRow(row: ShoppingRow, thumb: ImageBitmap?, region: Region, onOpenLink: (CatalogItem) -> Unit) {
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .height(UiConfig.SHOP_ROW)
                .clip(RoundedCornerShape(UiConfig.SHOP_ROW_CORNER))
                .background(VisualConfig.paneRowFill)
                .padding(start = UiConfig.SHOP_ROW_PADDING_START, end = UiConfig.SHOP_ROW_PADDING_END),
        horizontalArrangement = Arrangement.spacedBy(UiConfig.SHOP_ROW_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ThumbnailTile(row.type, thumb, UiConfig.SHOP_TILE, UiConfig.SHOP_TILE_CORNER, UiConfig.SHOP_SWATCH)
        Column(Modifier.weight(1f)) {
            Text(
                text = row.type.name,
                color = PicoTheme.colorScheme.labelPrimary,
                style = GaiaType.body,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text =
                    stringResource(
                        R.string.shopping_row_meta,
                        row.count,
                        stringResource(R.string.est_price, MoneyFormat.format(row.subtotal, region)),
                    ),
                color = PicoTheme.colorScheme.labelSecondary,
                style = GaiaType.caption,
                maxLines = 1,
            )
        }
        if (LinkConfig.LINKS_ENABLED && row.url != null) {
            Button(
                onClick = { onOpenLink(row.type) },
                size = ButtonDefaults.buttonSize(height = UiConfig.ROW_BUTTON_DP),
                shape = GaiaButtons.pill,
                colors = GaiaButtons.row(),
                contentPadding = PaddingValues(horizontal = UiConfig.SHOP_LINK_PADDING_H),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = region.shortLabel, style = GaiaType.caption, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                    Icon(
                        painter = painterResource(R.drawable.ic_gaia_external),
                        contentDescription = null,
                        modifier = Modifier.size(UiConfig.BUY_ICON),
                    )
                }
            }
        }
    }
}
