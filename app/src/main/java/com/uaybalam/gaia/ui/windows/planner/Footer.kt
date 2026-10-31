package com.uaybalam.gaia.ui.windows.planner

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.uaybalam.gaia.R
import com.uaybalam.gaia.config.UiConfig
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.ui.theme.GaiaType

/** The footer (UI-14). Static in Phase 1: the plan is empty until Phase 2. */
@Composable
fun Footer(modifier: Modifier = Modifier) {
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
        Text(text = stringResource(R.string.cost_zero), color = VisualConfig.accent, style = GaiaType.headline)
        Spacer(Modifier.weight(1f))
        Text(
            text = pluralStringResource(R.plurals.items_count, 0, 0),
            color = PicoTheme.colorScheme.labelPrimary,
            style = GaiaType.body,
        )
    }
}
