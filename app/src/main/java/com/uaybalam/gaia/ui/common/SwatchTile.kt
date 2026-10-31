package com.uaybalam.gaia.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import com.pico.spatial.ui.design.Text
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.core.catalog.CatalogItem
import com.uaybalam.gaia.ui.theme.GaiaType

/** An item's picture until Phase 5's thumbnails (D-40): its swatch as a circle with its initials, on the thumbnail tile. */
@Composable
fun SwatchTile(item: CatalogItem, tile: Dp, corner: Dp, swatch: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.size(tile).clip(RoundedCornerShape(corner)).background(VisualConfig.tile),
        contentAlignment = Alignment.Center,
    ) {
        val color = VisualConfig.swatch(item.swatch)
        Box(
            modifier = Modifier.size(swatch).clip(CircleShape).background(color),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = item.initials,
                color = if (color.luminance() > LIGHT_SWATCH) VisualConfig.onTileDark else VisualConfig.white,
                style = GaiaType.label,
            )
        }
    }
}

private const val LIGHT_SWATCH = 0.5f
