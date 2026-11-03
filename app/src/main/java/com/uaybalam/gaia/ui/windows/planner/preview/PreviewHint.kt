package com.uaybalam.gaia.ui.windows.planner.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.pico.spatial.ui.design.Text
import com.uaybalam.gaia.R
import com.uaybalam.gaia.config.UiConfig
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.ui.theme.GaiaType

/** UI-11's hint at the bottom center: how to turn the view and select an item. */
@Composable
fun PreviewHint(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(R.string.preview_hint),
        color = VisualConfig.primaryFill,
        style = GaiaType.caption,
        fontWeight = FontWeight.Bold,
        modifier =
            modifier
                .clip(RoundedCornerShape(UiConfig.HINT_CORNER))
                .background(VisualConfig.previewHint)
                .padding(horizontal = UiConfig.HINT_PADDING_H, vertical = UiConfig.HINT_PADDING_V),
    )
}
