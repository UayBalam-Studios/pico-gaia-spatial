package com.uaybalam.gaia.ui.stage.garden.dock

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.uaybalam.gaia.R
import com.uaybalam.gaia.config.UiConfig
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.core.config.DockConfig
import com.uaybalam.gaia.domain.NoticeKey
import com.uaybalam.gaia.ui.stage.garden.notice.noticeText
import com.uaybalam.gaia.ui.theme.GaiaType
import kotlin.math.min

/** The mini-map (UI-15), empty in Phase 1: the heading-up disc, its 5 m rings and the user's arrow. */
@Composable
fun MiniMap(notice: NoticeKey?, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(Modifier.size(UiConfig.DOCK_MAP)) {
            val radius = min(size.width, size.height) / 2
            drawCircle(color = VisualConfig.mapDisc, radius = radius)
            drawCircle(color = VisualConfig.mapRim, radius = radius, style = Stroke(UiConfig.DOCK_MAP_RIM.toPx()))
            val perMeter = (radius - MARGIN_DP * density) / DockConfig.MINIMAP_RADIUS_M.toFloat()
            var ring = RING_STEP_M
            while (ring < DockConfig.MINIMAP_RADIUS_M) {
                drawCircle(
                    color = VisualConfig.mapRing,
                    radius = ring.toFloat() * perMeter,
                    style = Stroke(UiConfig.DOCK_MAP_RIM.toPx()),
                )
                ring += RING_STEP_M
            }
            val c = Offset(size.width / 2, size.height / 2)
            val h = ARROW_HALF_DP * density
            val arrow =
                Path().apply {
                    moveTo(c.x, c.y - h)
                    lineTo(c.x + h * ARROW_WIDTH, c.y + h)
                    lineTo(c.x, c.y + h * ARROW_NOTCH)
                    lineTo(c.x - h * ARROW_WIDTH, c.y + h)
                    close()
                }
            drawPath(arrow, color = VisualConfig.white)
        }
        Spacer(Modifier.height(UiConfig.DOCK_STATUS_GAP))
        if (notice != null) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(UiConfig.BUTTON_ICON_GAP),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_gaia_pin),
                    contentDescription = null,
                    tint = PicoTheme.colorScheme.labelSecondary,
                    modifier = Modifier.size(UiConfig.DOCK_STATUS_ICON),
                )
                Text(
                    text = stringResource(noticeText(notice)),
                    color = PicoTheme.colorScheme.labelSecondary,
                    style = GaiaType.body,
                )
            }
        }
    }
}

private const val MARGIN_DP = 8f
private const val RING_STEP_M = 5.0
private const val ARROW_HALF_DP = 16f
private const val ARROW_WIDTH = 0.7f
private const val ARROW_NOTCH = 0.45f
