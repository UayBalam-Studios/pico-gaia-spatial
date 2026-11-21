package com.uaybalam.gaia.domain

import com.uaybalam.gaia.core.money.Region
import com.uaybalam.gaia.core.safety.ChecklistMode
import com.uaybalam.gaia.core.settings.AppSettings
import com.uaybalam.gaia.core.settings.LabelScale
import com.uaybalam.gaia.core.tour.TourId
import com.uaybalam.gaia.core.units.UnitSystem
import com.uaybalam.gaia.data.settings.SettingsStore
import com.uaybalam.gaia.log.GaiaLog
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/**
 * The app's Settings (FR-39): they apply live, and each change emits `settings_changed key value` under its DATA-05 name.
 * Main thread, except that [load] reads off it.
 */
class SettingsSession(private val store: SettingsStore, private val country: () -> String) {
    private val _state = MutableStateFlow(AppSettings.defaultFor(""))
    val state: StateFlow<AppSettings> = _state.asStateFlow()

    private val _loaded = MutableStateFlow(false)

    /** True once [load] has read the stored values, so a first-run decision (the tours) doesn't see the defaults. */
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    /** The stored values, read once before the first plan opens. */
    suspend fun load() {
        _state.value = withContext(Dispatchers.IO) { store.load(country()) }
        _loaded.value = true
    }

    /** A tour ran to its end or was skipped, or Settings asked for it again. `tour_*` events cover it, so it doesn't log here. */
    fun setTourDone(tour: TourId, done: Boolean) {
        val next = _state.value.withTourDone(tour, done)
        if (next == _state.value) return
        _state.value = next
        store.save(next)
    }

    fun setUnits(units: UnitSystem) = change("units", units) { it.withUnits(units) }

    fun setRegion(region: Region) = change("region", region) { it.copy(region = region) }

    fun setSnapOn(on: Boolean) = change("snap_on", on) { it.copy(snapOn = on) }

    /** Ignored unless it's one of the unit system's four steps (FR-24). */
    fun setGridStep(stepM: Double) = change("grid_step_m", stepM) { it.withGridStep(stepM) ?: it }

    fun setShowLabels(on: Boolean) = change("show_labels", on) { it.copy(showLabels = on) }

    fun setReduceMotion(on: Boolean) = change("reduce_motion", on) { it.copy(reduceMotion = on) }

    fun setLabelScale(scale: LabelScale) = change("label_scale", scale.factor) { it.copy(labelScale = scale) }

    fun setChecklistMode(mode: ChecklistMode) = change("checklist_mode", mode) { it.copy(checklistMode = mode) }

    fun setBreakMinutes(minutes: Int) = change("break_minutes", minutes) { it.copy(breakMinutes = minutes) }

    fun setDockFollow(on: Boolean) = change("dock_follow", on) { it.copy(dockFollow = on) }

    fun setFadeWalking(on: Boolean) = change("fade_walking", on) { it.copy(fadeWalking = on) }

    /** "Garden in its own volume": on opens the Garden volume beside a narrow PlannerWindow; off closes it. */
    fun setGardenVolume(on: Boolean) = change("garden_volume", on) { it.copy(gardenVolume = on) }

    /** "I'm ready", or DBG `checklist reset` with null (FR-33). Not a setting the user sees, so it doesn't log. */
    fun setChecklistDay(day: LocalDate?) {
        val next = _state.value.copy(checklistLastDay = day)
        _state.value = next
        store.save(next)
    }

    private fun change(key: String, value: Any, transform: (AppSettings) -> AppSettings) {
        val next = transform(_state.value)
        if (next == _state.value) return
        GaiaLog.evt("settings_changed", "key" to key, "value" to value)
        _state.value = next
        store.save(next)
    }
}
