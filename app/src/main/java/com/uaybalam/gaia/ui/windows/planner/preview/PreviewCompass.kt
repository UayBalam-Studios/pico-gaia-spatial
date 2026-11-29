package com.uaybalam.gaia.ui.windows.planner.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect
import com.uaybalam.gaia.R
import com.uaybalam.gaia.config.UiConfig
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.ui.theme.GaiaType

/**
 * The compass (UI-11; also the 2D map's north arrow, UI-11b): a 64 dp disc with the north arrow turned [angleDeg] clockwise
 * from up over north's letter, which doesn't turn. With [onClick] it's the preview's: a pinch turns north up the screen.
 */
@Composable
fun PreviewCompass(angleDeg: Double, onClick: (() -> Unit)?, modifier: Modifier = Modifier) {
    val description = stringResource(R.string.compass_cd)
    val base = modifier.size(UiConfig.COMPASS).clip(CircleShape)
    val tappable =
        if (onClick == null) {
            base
        } else {
            base.semantics { contentDescription = description }.spatialHoverEffect().clickable(onClick = onClick)
        }
    Column(
        modifier = tappable.background(VisualConfig.previewBar),
        verticalArrangement = Arrangement.spacedBy(UiConfig.COMPASS_LETTER_GAP, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_gaia_arrow_up),
            contentDescription = null,
            tint = VisualConfig.white,
            modifier = Modifier.size(UiConfig.COMPASS_ARROW).rotate(angleDeg.toFloat()),
        )
        Text(text = stringResource(R.string.north_letter), color = VisualConfig.white, style = GaiaType.label, fontWeight = FontWeight.ExtraBold)
    }
}
