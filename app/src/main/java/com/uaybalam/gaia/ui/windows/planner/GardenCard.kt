package com.uaybalam.gaia.ui.windows.planner

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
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
 * The Garden card, the main area in Phases 1–5 (UI-03). No mockup draws this full-size card, so it follows UI-03's text
 * with the compact card's look. The mockups' 1 dp border is left out: app-authored borders fail the design-style
 * verifier (R10).
 */
@Composable
fun GardenCard(site: Site, units: UnitSystem, onGoToGarden: (OpenSource) -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier =
            modifier
                .clip(RoundedCornerShape(UiConfig.MAIN_CORNER))
                .background(VisualConfig.gardenCardFill)
                .padding(UiConfig.CARD_PADDING),
        verticalArrangement = Arrangement.spacedBy(UiConfig.CARD_GAP),
    ) {
        Text(
            text = stringResource(R.string.garden_card_title),
            color = PicoTheme.colorScheme.labelPrimary,
            style = GaiaType.headline,
        )
        StatusLines(site, units)
        Spacer(Modifier.weight(1f))
        Tip(R.string.tip_shade)
        Tip(R.string.tip_lenses)
        Tip(R.string.tip_hazards)
        Text(
            text = stringResource(R.string.garden_indoor_caption),
            color = PicoTheme.colorScheme.labelSecondary,
            style = GaiaType.caption,
        )
        Spacer(Modifier.weight(1f))
        Button(
            onClick = { onGoToGarden(OpenSource.CARD) },
            modifier = Modifier.fillMaxWidth(),
            size = ButtonDefaults.buttonSize(height = UiConfig.CARD_GO_HEIGHT),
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
        )
        site.lastAlignedAtMs?.let { at ->
            val time = LAST_VISIT.format(Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()))
            Text(
                text = stringResource(R.string.garden_status_last, time),
                color = PicoTheme.colorScheme.labelSecondary,
                style = GaiaType.body,
            )
        }
    }
}

private val LAST_VISIT = DateTimeFormatter.ofPattern("MMM d, HH:mm", Locale.US)

@Composable
private fun Tip(text: Int) {
    Text(text = stringResource(text), color = PicoTheme.colorScheme.labelPrimary, style = GaiaType.body)
}
