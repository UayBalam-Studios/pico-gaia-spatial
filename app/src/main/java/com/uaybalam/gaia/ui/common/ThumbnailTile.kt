package com.uaybalam.gaia.ui.common

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.Dp
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.core.catalog.CatalogItem

/** An item's picture on its tile (UI-05, UI-16, UI-17): the thumbnail, or its swatch and initials when there's none yet (D-40). */
@Composable
fun ThumbnailTile(item: CatalogItem, thumb: ImageBitmap?, tile: Dp, corner: Dp, swatch: Dp, modifier: Modifier = Modifier) {
    if (thumb == null) {
        SwatchTile(item, tile, corner, swatch, modifier)
        return
    }
    Box(modifier = modifier.size(tile).clip(RoundedCornerShape(corner)).background(VisualConfig.tile)) {
        Image(bitmap = thumb, contentDescription = null, modifier = Modifier.fillMaxSize())
    }
}
