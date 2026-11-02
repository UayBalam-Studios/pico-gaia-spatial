package com.uaybalam.gaia.ui.stage.garden.dock

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect
import com.uaybalam.gaia.R
import com.uaybalam.gaia.config.UiConfig
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.core.plan.Measurement
import com.uaybalam.gaia.core.units.UnitSystem
import com.uaybalam.gaia.core.units.Units
import com.uaybalam.gaia.ui.theme.GaiaType

/** What the Measure panel's buttons do. */
class MeasureActions(val onFromFeet: () -> Unit, val onClearAll: () -> Unit)

/**
 * The dock's Measure panel (UI-20, mockup 12): "From my feet", the tapes so far, and Clear all. A row's highlight only says which tape
 * you're reading; nothing else depends on it, so it stays in this panel.
 */
@Composable
fun MeasurePanel(
    measurements: List<Measurement>,
    units: UnitSystem,
    canUseFeet: Boolean,
    actions: MeasureActions,
    modifier: Modifier = Modifier,
) {
    var highlighted by remember { mutableStateOf<Int?>(null) }
    Column(modifier = modifier.fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(UiConfig.DOCK_PANEL_GAP)) {
        Text(text = stringResource(R.string.measure_hint), color = PicoTheme.colorScheme.labelPrimary, style = GaiaType.title)
        if (canUseFeet) DockPrimaryButton(R.drawable.ic_gaia_feet, stringResource(R.string.from_my_feet), actions.onFromFeet)
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(UiConfig.DOCK_ROW_GAP),
        ) {
            if (measurements.isEmpty()) {
                Text(text = stringResource(R.string.measure_empty), color = PicoTheme.colorScheme.labelSecondary, style = GaiaType.body)
            }
            measurements.forEachIndexed { index, tape ->
                TapeRow(index, tape, units, index == highlighted) { highlighted = index.takeIf { it != highlighted } }
            }
        }
        if (measurements.isNotEmpty()) {
            DockTwoTapButton(
                text = stringResource(R.string.clear_all),
                armedText = stringResource(R.string.tap_again_clear),
                onConfirm = actions.onClearAll,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun TapeRow(index: Int, tape: Measurement, units: UnitSystem, selected: Boolean, onClick: () -> Unit) {
    val corner = UiConfig.DOCK_ROW_CORNER
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .height(UiConfig.DOCK_ROW_DP)
                .clip(RoundedCornerShape(corner))
                .spatialHoverEffect()
                .clickable(onClick = onClick)
                .background(if (selected) VisualConfig.measureRowFill else VisualConfig.rowFill)
                .drawWithContent {
                    drawContent()
                    if (selected) {
                        val radius = corner.toPx()
                        drawRoundRect(color = VisualConfig.measure, cornerRadius = CornerRadius(radius, radius), style = Stroke(UiConfig.DOCK_EDGE_RING.toPx()))
                    }
                }
                .padding(horizontal = UiConfig.DOCK_ROW_PADDING),
        horizontalArrangement = Arrangement.spacedBy(UiConfig.DOCK_PANEL_ROW_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(UiConfig.DOCK_TAPE_GLYPH_W, UiConfig.DOCK_TAPE_GLYPH_H)
                .clip(RoundedCornerShape(UiConfig.DOCK_TAPE_GLYPH_H))
                .background(VisualConfig.measure),
        )
        Text(
            text = stringResource(R.string.measure_row, index + 1, Units.length(tape.length, units)),
            color = PicoTheme.colorScheme.labelPrimary,
            style = GaiaType.body,
            fontWeight = FontWeight.ExtraBold,
        )
    }
}
