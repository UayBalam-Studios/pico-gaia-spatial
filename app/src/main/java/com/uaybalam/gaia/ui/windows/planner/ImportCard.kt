package com.uaybalam.gaia.ui.windows.planner

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.Text
import com.uaybalam.gaia.R
import com.uaybalam.gaia.config.UiConfig
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.core.units.UnitSystem
import com.uaybalam.gaia.core.units.Units
import com.uaybalam.gaia.domain.BoundaryPreview
import com.uaybalam.gaia.ui.theme.GaiaButtons
import com.uaybalam.gaia.ui.theme.GaiaType

/**
 * The import preview's card (FR-37, UI-11): the file's name, its format, points and area, then Cancel and "Use this boundary".
 * It takes the hint's place at the bottom of the main area, on the same dark plate.
 */
@Composable
fun ImportCard(preview: BoundaryPreview, units: UnitSystem, onApply: () -> Unit, onCancel: () -> Unit, modifier: Modifier = Modifier) {
    val result = preview.result
    Column(
        modifier =
            modifier
                .width(UiConfig.IMPORT_CARD_WIDTH)
                .clip(RoundedCornerShape(UiConfig.IMPORT_CARD_CORNER))
                .background(VisualConfig.previewBar)
                .padding(UiConfig.IMPORT_CARD_PADDING),
        verticalArrangement = Arrangement.spacedBy(UiConfig.ROW_GAP),
    ) {
        Text(text = preview.fileName, color = VisualConfig.primaryFill, style = GaiaType.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            text = pluralStringResource(R.plurals.import_facts, result.points, result.format.evt, result.points, Units.area(result.areaM2, units)),
            color = VisualConfig.primaryFill,
            style = GaiaType.caption,
            maxLines = 1,
        )
        Row(
            modifier = Modifier.padding(top = UiConfig.ROW_GAP),
            horizontalArrangement = Arrangement.spacedBy(UiConfig.TILE_GAP),
        ) {
            Button(
                onClick = onCancel,
                modifier = Modifier.weight(1f),
                size = ButtonDefaults.buttonSize(height = UiConfig.BUTTON_DP),
                shape = GaiaButtons.pill,
                colors = GaiaButtons.onPlate(),
            ) {
                Text(text = stringResource(R.string.cancel), maxLines = 1)
            }
            Button(
                onClick = onApply,
                modifier = Modifier.weight(1f),
                size = ButtonDefaults.buttonSize(height = UiConfig.BUTTON_DP),
                shape = GaiaButtons.pill,
                colors = GaiaButtons.primary(),
            ) {
                Text(text = stringResource(R.string.use_boundary), maxLines = 1)
            }
        }
    }
}
