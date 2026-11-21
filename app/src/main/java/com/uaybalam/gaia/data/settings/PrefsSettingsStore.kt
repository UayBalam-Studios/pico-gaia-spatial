package com.uaybalam.gaia.data.settings

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.uaybalam.gaia.core.money.Region
import com.uaybalam.gaia.core.safety.ChecklistMode
import com.uaybalam.gaia.core.settings.AppSettings
import com.uaybalam.gaia.core.settings.LabelScale
import com.uaybalam.gaia.core.units.UnitSystem
import java.time.DateTimeException
import java.time.LocalDate

/** Where Settings live (TECH-05). */
interface SettingsStore {
    /** Blocking, so it runs off Main. [country] picks the defaults for what's never been chosen (D-20, D-21). */
    fun load(country: String): AppSettings

    /** Main thread, after [load]: the write itself happens in the background. */
    fun save(settings: AppSettings)
}

/**
 * Settings in SharedPreferences `gaia_prefs` (DATA-05). A missing or unreadable value is its default. The first read, which
 * touches the disk, happens in [load] off Main, so StrictMode sees no disk access on Main.
 */
class PrefsSettingsStore(private val context: Context) : SettingsStore {
    private val prefs: SharedPreferences by lazy { context.getSharedPreferences(NAME, Context.MODE_PRIVATE) }

    override fun load(country: String): AppSettings {
        val defaults = AppSettings.defaultFor(country)
        val units = enumOf(read(null) { prefs.getString(UNITS, null) }) ?: defaults.units
        val stored =
            AppSettings(
                units = units,
                region = enumOf<Region>(read(null) { prefs.getString(REGION, null) }) ?: defaults.region,
                snapOn = read(defaults.snapOn) { prefs.getBoolean(SNAP_ON, defaults.snapOn) },
                showLabels = read(defaults.showLabels) { prefs.getBoolean(SHOW_LABELS, defaults.showLabels) },
                reduceMotion = read(defaults.reduceMotion) { prefs.getBoolean(REDUCE_MOTION, defaults.reduceMotion) },
                labelScale = LabelScale.of(read(defaults.labelScale.factor.toFloat()) { prefs.getFloat(LABEL_SCALE, defaults.labelScale.factor.toFloat()) }.toDouble()),
                checklistMode = enumOf<ChecklistMode>(read(null) { prefs.getString(CHECKLIST_MODE, null) }) ?: defaults.checklistMode,
                checklistLastDay = day(read(null) { prefs.getString(CHECKLIST_LAST_DAY, null) }),
                breakMinutes = read(defaults.breakMinutes) { prefs.getInt(BREAK_MINUTES, defaults.breakMinutes) },
                dockFollow = read(defaults.dockFollow) { prefs.getBoolean(DOCK_FOLLOW, defaults.dockFollow) },
                fadeWalking = read(defaults.fadeWalking) { prefs.getBoolean(FADE_WALKING, defaults.fadeWalking) },
                gardenVolume = read(defaults.gardenVolume) { prefs.getBoolean(GARDEN_VOLUME, defaults.gardenVolume) },
                tourWindowDone = read(defaults.tourWindowDone) { prefs.getBoolean(TOUR_WINDOW_DONE, defaults.tourWindowDone) },
                tourGardenDone = read(defaults.tourGardenDone) { prefs.getBoolean(TOUR_GARDEN_DONE, defaults.tourGardenDone) },
            )
        // Stored as a float, so it's matched back to the unit system's list rather than trusted to the last digit.
        val step = read(AppSettings.defaultStep(units).toFloat()) { prefs.getFloat(GRID_STEP_M, AppSettings.defaultStep(units).toFloat()) }
        return stored.withGridStep(step.toDouble()) ?: stored
    }

    override fun save(settings: AppSettings) {
        prefs.edit {
            putString(UNITS, settings.units.name)
            putString(REGION, settings.region.name)
            putBoolean(SNAP_ON, settings.snapOn)
            putFloat(GRID_STEP_M, settings.gridStepM.toFloat())
            putBoolean(SHOW_LABELS, settings.showLabels)
            putBoolean(REDUCE_MOTION, settings.reduceMotion)
            putFloat(LABEL_SCALE, settings.labelScale.factor.toFloat())
            putString(CHECKLIST_MODE, settings.checklistMode.name)
            val day = settings.checklistLastDay
            if (day == null) remove(CHECKLIST_LAST_DAY) else putString(CHECKLIST_LAST_DAY, day.toString())
            putInt(BREAK_MINUTES, settings.breakMinutes)
            putBoolean(DOCK_FOLLOW, settings.dockFollow)
            putBoolean(FADE_WALKING, settings.fadeWalking)
            putBoolean(GARDEN_VOLUME, settings.gardenVolume)
            putBoolean(TOUR_WINDOW_DONE, settings.tourWindowDone)
            putBoolean(TOUR_GARDEN_DONE, settings.tourGardenDone)
        }
    }

    private fun day(text: String?): LocalDate? =
        try {
            text?.let(LocalDate::parse)
        } catch (e: DateTimeException) {
            null
        }

    private inline fun <reified T : Enum<T>> enumOf(name: String?): T? = enumValues<T>().firstOrNull { it.name == name }

    /** A value stored with another type reads as [default]. */
    private inline fun <T> read(default: T, get: () -> T): T =
        try {
            get()
        } catch (e: ClassCastException) {
            default
        }

    private companion object {
        const val NAME = "gaia_prefs"
        const val UNITS = "units"
        const val REGION = "region"
        const val SNAP_ON = "snap_on"
        const val GRID_STEP_M = "grid_step_m"
        const val SHOW_LABELS = "show_labels"
        const val REDUCE_MOTION = "reduce_motion"
        const val LABEL_SCALE = "label_scale"
        const val CHECKLIST_MODE = "checklist_mode"
        const val CHECKLIST_LAST_DAY = "checklist_last_day"
        const val BREAK_MINUTES = "break_minutes"
        const val DOCK_FOLLOW = "dock_follow"
        const val FADE_WALKING = "fade_walking"
        const val GARDEN_VOLUME = "garden_volume"
        const val TOUR_WINDOW_DONE = "tour_window_done"
        const val TOUR_GARDEN_DONE = "tour_garden_done"
    }
}
