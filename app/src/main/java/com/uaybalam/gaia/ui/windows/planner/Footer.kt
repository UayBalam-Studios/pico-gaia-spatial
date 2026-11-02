package com.uaybalam.gaia.ui.windows.planner

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect
import com.uaybalam.gaia.R
import com.uaybalam.gaia.config.UiConfig
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.ui.theme.GaiaType

/** The footer (UI-14): the estimated cost, the item count and, when there are any, the warnings chip. */
@Composable
fun Footer(total: String, count: Int, warnings: Int, onWarnings: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().height(UiConfig.FOOTER_HEIGHT),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.estimated_cost),
            color = PicoTheme.colorScheme.labelSecondary,
            style = GaiaType.label,
        )
        Spacer(Modifier.width(UiConfig.HEADER_GAP))
        Text(text = total, color = VisualConfig.accent, style = GaiaType.headline)
        Spacer(Modifier.weight(1f))
        Text(
            text = pluralStringResource(R.plurals.items_count, count, count),
            color = PicoTheme.colorScheme.labelPrimary,
            style = GaiaType.body,
        )
        if (warnings > 0) {
            Spacer(Modifier.width(UiConfig.HEADER_GAP))
            Box(
                modifier =
                    Modifier.height(UiConfig.FOOTER_WARNING_H)
                        .clip(RoundedCornerShape(UiConfig.FOOTER_WARNING_H))
                        .spatialHoverEffect()
                        .clickable(onClick = onWarnings)
                        .background(VisualConfig.warningChipFill)
                        .padding(horizontal = UiConfig.FOOTER_WARNING_PADDING),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = pluralStringResource(R.plurals.warnings_count, warnings, warnings),
                    color = PicoTheme.colorScheme.labelPrimary,
                    style = GaiaType.body,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}
