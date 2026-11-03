package com.uaybalam.gaia.ui.windows.planner

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.uaybalam.gaia.R
import com.uaybalam.gaia.config.UiConfig
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.core.garden.MarkerId
import com.uaybalam.gaia.core.plan.Site
import com.uaybalam.gaia.core.units.UnitSystem
import com.uaybalam.gaia.core.units.Units
import com.uaybalam.gaia.domain.OpenSource
import com.uaybalam.gaia.ui.theme.GaiaButtons
import com.uaybalam.gaia.ui.theme.GaiaType
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.hypot

/**
 * The compact Garden card atop the Summary pane from Phase 6 (UI-03, mockups 14–16): the title, the status lines and a full-width
 * "Go to garden". The mockups' 1 dp border is left out: app-authored borders fail the design-style verifier (R10).
 */
@Composable
fun GardenCard(site: Site, units: UnitSystem, onGoToGarden: (OpenSource) -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .height(UiConfig.COMPACT_CARD_HEIGHT)
                .clip(RoundedCornerShape(UiConfig.COMPACT_CARD_CORNER))
                .background(VisualConfig.gardenCardFill)
                .padding(UiConfig.COMPACT_CARD_PADDING),
    ) {
        Text(
            text = stringResource(R.string.garden_card_title),
            color = PicoTheme.colorScheme.labelPrimary,
            style = GaiaType.title,
        )
        Spacer(Modifier.height(UiConfig.COMPACT_CARD_GAP))
        StatusLines(site, units)
        Spacer(Modifier.weight(1f))
        Button(
            onClick = { onGoToGarden(OpenSource.CARD) },
            modifier = Modifier.fillMaxWidth(),
            size = ButtonDefaults.buttonSize(height = UiConfig.BUTTON_DP),
            shape = GaiaButtons.pill,
            colors = GaiaButtons.primary(),
        ) {
            Text(text = stringResource(R.string.go_to_garden))
        }
    }
}

/** "Not placed in your garden yet", or the markers over the last visit, in the device's time zone (UI-03). */
@Composable
private fun StatusLines(site: Site, units: UnitSystem) {
    val a = site.marker(MarkerId.A)
    val b = site.marker(MarkerId.B)
    if (a == null || b == null) {
        Text(
            text = stringResource(R.string.garden_status_new),
            color = PicoTheme.colorScheme.labelSecondary,
            style = GaiaType.body,
        )
        return
    }
    Column {
        Text(
            text =
                stringResource(
                    R.string.garden_status_markers,
                    a.label,
                    b.label,
                    Units.length(hypot(b.x - a.x, b.z - a.z), units),
                ),
            color = PicoTheme.colorScheme.labelSecondary,
            style = GaiaType.body,
            maxLines = 1,
        )
        site.lastAlignedAtMs?.let { at ->
            val time = LAST_VISIT.format(Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()))
            Text(
                text = stringResource(R.string.garden_status_last, time),
                color = PicoTheme.colorScheme.labelSecondary,
                style = GaiaType.body,
                maxLines = 1,
            )
        }
    }
}

private val LAST_VISIT = DateTimeFormatter.ofPattern("MMM d, HH:mm", Locale.US)
