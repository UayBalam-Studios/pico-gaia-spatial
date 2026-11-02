package com.uaybalam.gaia.ui.stage.garden.dock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.IconButton
import com.pico.spatial.ui.design.IconButtonDefaults
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Slider
import com.pico.spatial.ui.design.Text
import com.uaybalam.gaia.R
import com.uaybalam.gaia.config.UiConfig
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.core.config.SunConfig
import com.uaybalam.gaia.core.geo.GeoPoint
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.plan.SunMode
import com.uaybalam.gaia.core.sun.SunClock
import com.uaybalam.gaia.core.sun.SunReadout
import com.uaybalam.gaia.domain.SunState
import com.uaybalam.gaia.ui.common.LocationFields
import com.uaybalam.gaia.ui.theme.GaiaButtons
import com.uaybalam.gaia.ui.theme.GaiaType
import com.uaybalam.gaia.ui.windows.planner.inspector.Segments
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.roundToInt

/** What the Sun panel's controls do. */
class SunActions(
    val onMode: (SunMode) -> Unit,
    val onDay: (LocalDate) -> Unit,
    val onToday: () -> Unit,
    val onMinute: (Int) -> Unit,
    val onShadows: (Boolean) -> Unit,
    val onFacingNorth: () -> Unit,
    val onLocation: (GeoPoint) -> Unit,
)

/**
 * The dock's Sun panel (UI-21, mockup 07): Now or Pick a time, the date and the slider, the Sun shadows switch, the readout and
 * "I'm facing north". Without a location or north it asks for them (F9).
 */
@Composable
fun SunPanel(plan: Plan, sun: SunState, actions: SunActions, modifier: Modifier = Modifier) {
    if (plan.plot.location == null || plan.plot.northBearingDeg == null) {
        NeedsLocation(plan, actions, modifier)
        return
    }
    Column(modifier = modifier.fillMaxHeight()) {
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(UiConfig.DOCK_SUN_GAP),
        ) {
            Segments(
                options = listOf(SunMode.NOW to stringResource(R.string.sun_now), SunMode.CHOSEN to stringResource(R.string.sun_pick)),
                selected = plan.sun.mode,
                onSelect = actions.onMode,
                modifier = Modifier.fillMaxWidth(),
                height = UiConfig.DOCK_SEGMENT_HEIGHT,
                itemHeight = UiConfig.DOCK_SEGMENT_ITEM,
            )
            if (plan.sun.mode == SunMode.CHOSEN) {
                sun.date?.let { DateRow(it, actions) }
                TimeCard(plan.sun.minuteOfDay, actions.onMinute)
            }
            SwitchRow(stringResource(R.string.sun_shadows), plan.sun.shadows, actions.onShadows)
            sun.angles?.let { Readout(SunReadout.of(it)) }
        }
        Spacer(Modifier.height(UiConfig.DOCK_PANEL_ROW_GAP))
        DockPrimaryButton(R.drawable.ic_gaia_compass, stringResource(R.string.facing_north), actions.onFacingNorth, primary = false)
    }
}

/** F9's third step: what the sun needs, and the two ways to give it. */
@Composable
private fun NeedsLocation(plan: Plan, actions: SunActions, modifier: Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(UiConfig.DOCK_SUN_GAP),
    ) {
        Text(text = stringResource(R.string.sun_needs), color = PicoTheme.colorScheme.labelPrimary, style = GaiaType.title)
        DockPrimaryButton(R.drawable.ic_gaia_compass, stringResource(R.string.facing_north), actions.onFacingNorth)
        LocationFields(plan.plot.location, UiConfig.DOCK_BUTTON_DP, actions.onLocation)
    }
}

@Composable
private fun DateRow(date: LocalDate, actions: SunActions) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(UiConfig.DOCK_DATE_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DayButton(R.drawable.ic_gaia_chevron_left, R.string.day_earlier) { actions.onDay(date.minusDays(1)) }
        Text(
            text = date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)),
            color = PicoTheme.colorScheme.labelPrimary,
            style = GaiaType.title,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        DayButton(R.drawable.ic_gaia_chevron_right, R.string.day_later) { actions.onDay(date.plusDays(1)) }
        DockRowButton(stringResource(R.string.today), actions.onToday)
    }
}

@Composable
private fun DayButton(icon: Int, description: Int, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        size = IconButtonDefaults.iconButtonSize(UiConfig.DOCK_BUTTON_DP),
        colors = GaiaButtons.roundIcon(selected = false),
    ) {
        Icon(painter = painterResource(icon), contentDescription = stringResource(description), modifier = Modifier.size(UiConfig.DOCK_ICON))
    }
}

/** The time card (118 dp): its value, the slider from 04:00 to 23:00 in 15-minute steps, and the end labels (D-42). */
@Composable
private fun TimeCard(minute: Int, onMinute: (Int) -> Unit) {
    Column(
        modifier =
            Modifier.fillMaxWidth()
                .height(UiConfig.DOCK_TIME_CARD)
                .clip(RoundedCornerShape(UiConfig.DOCK_PANEL_CORNER))
                .background(VisualConfig.rowFill)
                .padding(horizontal = UiConfig.DOCK_TIME_PADDING_H, vertical = UiConfig.DOCK_TIME_PADDING_V),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.sun_time),
                color = PicoTheme.colorScheme.labelSecondary,
                style = GaiaType.body,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            Text(text = SunClock.clockText(minute), color = PicoTheme.colorScheme.labelPrimary, style = GaiaType.headline)
        }
        Slider(
            value = minute.toFloat(),
            onValueChange = { onMinute(it.roundToInt()) },
            modifier = Modifier.fillMaxWidth(),
            valueRange = SunConfig.SLIDER_MIN_MINUTE.toFloat()..SunConfig.SLIDER_MAX_MINUTE.toFloat(),
        )
        Row(modifier = Modifier.fillMaxWidth()) {
            EndLabel(SunConfig.SLIDER_MIN_MINUTE, Modifier.weight(1f))
            EndLabel(SunConfig.SLIDER_MAX_MINUTE)
        }
    }
}

@Composable
private fun EndLabel(minute: Int, modifier: Modifier = Modifier) {
    Text(text = SunClock.clockText(minute), color = PicoTheme.colorScheme.labelSecondary, style = GaiaType.caption, modifier = modifier)
}

@Composable
private fun Readout(readout: SunReadout) {
    val text =
        when (readout) {
            SunReadout.Below -> stringResource(R.string.sun_below)
            is SunReadout.East -> stringResource(R.string.sun_readout_east, readout.fromNorthDeg, readout.upDeg)
            is SunReadout.West -> stringResource(R.string.sun_readout_west, readout.fromNorthDeg, readout.upDeg)
        }
    Row(
        modifier = Modifier.padding(horizontal = UiConfig.DOCK_READOUT_PADDING),
        horizontalArrangement = Arrangement.spacedBy(UiConfig.DOCK_STATUS_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_gaia_sun),
            contentDescription = null,
            tint = VisualConfig.checklistAmber,
            modifier = Modifier.size(UiConfig.DOCK_ICON),
        )
        Text(text = text, color = PicoTheme.colorScheme.labelPrimary, style = GaiaType.title)
    }
}
