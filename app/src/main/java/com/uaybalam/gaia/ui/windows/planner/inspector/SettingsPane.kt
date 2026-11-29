package com.uaybalam.gaia.ui.windows.planner.inspector

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.Option
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.SegmentControl
import com.pico.spatial.ui.design.SegmentControlDefaults
import com.pico.spatial.ui.design.SegmentItem
import com.pico.spatial.ui.design.Text
import com.uaybalam.gaia.R
import com.uaybalam.gaia.config.PlatformConfig
import com.uaybalam.gaia.config.UiConfig
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.core.config.SafetyConfig
import com.uaybalam.gaia.core.money.Region
import com.uaybalam.gaia.core.settings.AppLanguage
import com.uaybalam.gaia.core.settings.AppSettings
import com.uaybalam.gaia.core.settings.LabelScale
import com.uaybalam.gaia.core.units.UnitSystem
import com.uaybalam.gaia.core.units.Units
import com.uaybalam.gaia.ui.stage.garden.dock.GaiaSwitch
import com.uaybalam.gaia.ui.theme.GaiaButtons
import com.uaybalam.gaia.ui.theme.GaiaType
import kotlin.math.abs

/** What the Settings pane's controls do. Each applies live (FR-39). */
class SettingsActions(
    val onBack: () -> Unit,
    val onLanguage: (AppLanguage) -> Unit,
    val onBreakMinutes: (Int) -> Unit,
    val onDockFollow: (Boolean) -> Unit,
    val onFadeWalking: (Boolean) -> Unit,
    val onShowLabels: (Boolean) -> Unit,
    val onSnapOn: (Boolean) -> Unit,
    val onReduceMotion: (Boolean) -> Unit,
    val onUnits: (UnitSystem) -> Unit,
    val onGridStep: (Double) -> Unit,
    val onLabelScale: (LabelScale) -> Unit,
    val onRegion: (Region) -> Unit,
    val onGardenVolume: (Boolean) -> Unit,
    val onTakeTour: () -> Unit,
    val onControls: () -> Unit,
    val onGardenTour: (Boolean) -> Unit,
)

/**
 * The Settings pane (UI-08, mockup 20), in the PRD's order, under Language (2026-11-29), which comes first so that someone who can't
 * read the rest finds it. [language] is null where the platform can't hold a choice.
 */
@Composable
fun SettingsPane(settings: AppSettings, language: AppLanguage?, actions: SettingsActions, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(UiConfig.PANE_GAP),
    ) {
        PaneTitle(R.string.settings_title, actions.onBack)
        if (language != null) {
            Titled(R.string.language) {
                Segments(
                    options = AppLanguage.entries.map { it to stringResource(languageLabel(it)) },
                    selected = language,
                    onSelect = actions.onLanguage,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        CapsLabel(R.string.outdoors_caps)
        Titled(R.string.break_setting) {
            Segments(
                options = SafetyConfig.BREAK_CHOICES_MIN.map { it to stringResource(breakLabel(it)) },
                selected = settings.breakMinutes,
                onSelect = actions.onBreakMinutes,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Column {
            SwitchRow(R.string.dock_follows, settings.dockFollow, actions.onDockFollow)
            if (PlatformConfig.FADES_ON) SwitchRow(R.string.fade_walking, settings.fadeWalking, actions.onFadeWalking)
            SwitchRow(R.string.labels_in_garden, settings.showLabels, actions.onShowLabels)
            SwitchRow(R.string.snap_to_grid, settings.snapOn, actions.onSnapOn)
            SwitchRow(R.string.reduce_motion, settings.reduceMotion, actions.onReduceMotion)
        }
        OnTitleRow(R.string.units) {
            Segments(
                options = listOf(UnitSystem.METRIC to stringResource(R.string.metric), UnitSystem.IMPERIAL to stringResource(R.string.imperial)),
                selected = settings.units,
                onSelect = actions.onUnits,
                modifier = Modifier.width(UiConfig.SEGMENT_ON_ROW_WIDTH),
            )
        }
        OnTitleRow(R.string.grid_step) {
            val steps = AppSettings.gridSteps(settings.units)
            Segments(
                options = steps.map { it to Units.gridStep(it, settings.units) },
                selected = steps.firstOrNull { abs(it - settings.gridStepM) < STEP_EPSILON } ?: settings.gridStepM,
                onSelect = actions.onGridStep,
                modifier = Modifier.width(UiConfig.SEGMENT_ON_ROW_WIDTH),
            )
        }
        OnTitleRow(R.string.label_size) {
            Segments(
                options = LabelScale.entries.map { it to stringResource(R.string.label_percent, it.percent) },
                selected = settings.labelScale,
                onSelect = actions.onLabelScale,
                modifier = Modifier.width(UiConfig.SEGMENT_ON_ROW_WIDTH),
            )
        }
        Titled(R.string.store) {
            Column(verticalArrangement = Arrangement.spacedBy(UiConfig.ROW_GAP)) {
                Region.entries.forEach { region ->
                    StoreRow(region, region == settings.region) { actions.onRegion(region) }
                }
            }
        }
        CapsLabel(R.string.indoors_caps)
        Column {
            SwitchRow(R.string.garden_volume, settings.gardenVolume, actions.onGardenVolume)
            AboutLine(stringResource(R.string.garden_volume_caption))
        }
        Help(gardenTourDue = !settings.tourGardenDone, actions)
        About()
    }
}

private fun breakLabel(minutes: Int): Int =
    when (minutes) {
        BREAK_15 -> R.string.break_15
        BREAK_20 -> R.string.break_20
        BREAK_30 -> R.string.break_30
        else -> R.string.off
    }

private fun languageLabel(language: AppLanguage): Int =
    when (language) {
        AppLanguage.SYSTEM -> R.string.language_system
        AppLanguage.ENGLISH -> R.string.language_english
        AppLanguage.SPANISH -> R.string.language_spanish
        AppLanguage.CHINESE -> R.string.language_chinese
    }

private fun storeLabel(region: Region): Int =
    when (region) {
        Region.MX -> R.string.store_mx
        Region.US -> R.string.store_us
        Region.UK -> R.string.store_uk
    }

/** A setting under its title. */
@Composable
private fun Titled(title: Int, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(UiConfig.SETTINGS_TITLE_GAP)) {
        SettingTitle(title)
        content()
    }
}

/** A setting on its title's row. */
@Composable
private fun OnTitleRow(title: Int, content: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f)) { SettingTitle(title) }
        content()
    }
}

@Composable
private fun SettingTitle(title: Int) {
    Text(text = stringResource(title), color = PicoTheme.colorScheme.labelPrimary, style = GaiaType.body, fontWeight = FontWeight.Bold)
}

/** A SegmentControl with the mockups' selected fill (SP-12: 44 dp segments in a 52 dp control). */
@Composable
internal fun <T> Segments(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier,
    height: Dp = UiConfig.SEGMENT_HEIGHT,
    itemHeight: Dp = UiConfig.SEGMENT_ITEM_HEIGHT,
) {
    SegmentControl(modifier = modifier.height(height), cornerRadius = height / 2) {
        options.forEach { (value, label) ->
            SegmentItem(
                selected = value == selected,
                onClick = { onSelect(value) },
                modifier = Modifier.weight(1f).height(itemHeight),
                colors =
                    SegmentControlDefaults.colors(
                        selectedItemBackgroundColor = VisualConfig.primaryFill,
                        selectedItemContentColor = VisualConfig.onPrimaryFill,
                    ),
                title = { Text(text = label, maxLines = 1) },
            )
        }
    }
}

/** The whole row toggles (SP-12). */
@Composable
private fun SwitchRow(title: Int, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().height(UiConfig.SETTINGS_SWITCH_ROW).clickable { onChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.weight(1f)) { SettingTitle(title) }
        GaiaSwitch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun StoreRow(region: Region, selected: Boolean, onSelect: () -> Unit) {
    // The SDK's Option holds its own label and selected state, so it is the row.
    Option(
        selected = selected,
        onSelectChange = { onSelect() },
        modifier = Modifier.fillMaxWidth().height(UiConfig.SETTINGS_STORE_ROW),
    ) {
        Text(text = stringResource(storeLabel(region)))
    }
}

/** "HELP": the window tour, the controls guide, and whether the garden's tour starts on the next visit. */
@Composable
private fun Help(gardenTourDue: Boolean, actions: SettingsActions) {
    CapsLabel(R.string.help_caps)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(UiConfig.TILE_GAP)) {
        HelpButton(R.drawable.ic_gaia_help, R.string.help_tour, primary = true, actions.onTakeTour, Modifier.weight(1f))
        HelpButton(R.drawable.ic_gaia_controller, R.string.help_controls, primary = false, actions.onControls, Modifier.weight(1f))
    }
    Column {
        SwitchRow(R.string.help_garden_tour, gardenTourDue, actions.onGardenTour)
        AboutLine(stringResource(R.string.help_caption))
    }
}

@Composable
private fun HelpButton(icon: Int, text: Int, primary: Boolean, onClick: () -> Unit, modifier: Modifier) {
    Button(
        onClick = onClick,
        modifier = modifier,
        size = ButtonDefaults.buttonSize(height = UiConfig.BUTTON_DP),
        shape = GaiaButtons.pill,
        colors = if (primary) GaiaButtons.primary() else GaiaButtons.secondary(),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(UiConfig.BUTTON_ICON_GAP), verticalAlignment = Alignment.CenterVertically) {
            Icon(painter = painterResource(icon), contentDescription = null, modifier = Modifier.size(UiConfig.BUTTON_ICON))
            Text(text = stringResource(text), maxLines = 1)
        }
    }
}

/** UI-08's text, which PRIV-05 says stays exactly this. */
@Composable
private fun About() {
    val context = LocalContext.current
    val version = context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
    Titled(R.string.about) {
        Column(verticalArrangement = Arrangement.spacedBy(UiConfig.ROW_GAP)) {
            AboutLine(stringResource(R.string.about_version, version))
            AboutLine(stringResource(R.string.about_studio))
            AboutLine(stringResource(R.string.about_prices))
            AboutLine(stringResource(R.string.about_amazon))
            AboutLine(stringResource(R.string.about_links))
            AboutLine(stringResource(R.string.about_privacy))
        }
    }
}

@Composable
private fun AboutLine(text: String) {
    Text(text = text, color = PicoTheme.colorScheme.labelSecondary, style = GaiaType.caption)
}

private const val BREAK_15 = 15
private const val BREAK_20 = 20
private const val BREAK_30 = 30
private const val STEP_EPSILON = 1e-6
