package com.uaybalam.gaia.core.settings

import com.uaybalam.gaia.core.config.GridConfig
import com.uaybalam.gaia.core.config.SafetyConfig
import com.uaybalam.gaia.core.editor.SnapSettings
import com.uaybalam.gaia.core.money.Region
import com.uaybalam.gaia.core.money.RegionDefaults
import com.uaybalam.gaia.core.safety.ChecklistMode
import com.uaybalam.gaia.core.tour.TourId
import com.uaybalam.gaia.core.units.UnitSystem
import com.uaybalam.gaia.core.units.Units
import java.time.LocalDate
import kotlin.math.abs

/** Settings' label size (UI-25): 100%, 125% or 150% on the garden's 3D labels. */
enum class LabelScale(val factor: Double, val percent: Int) {
    NORMAL(1.0, 100),
    LARGE(1.25, 125),
    LARGEST(1.5, 150),
    ;

    companion object {
        /** A stored factor; anything else is 100%. */
        fun of(factor: Double): LabelScale = parse(factor) ?: NORMAL

        fun parse(factor: Double?): LabelScale? = entries.firstOrNull { factor != null && abs(it.factor - factor) < EPSILON }

        private const val EPSILON = 1e-6
    }
}

/**
 * The Settings choices (FR-39, DATA-05) with their defaults: units and region from the device's country (D-20, D-21), and
 * the day the outdoor checklist was last accepted (FR-33). Pure.
 */
data class AppSettings(
    val units: UnitSystem,
    val region: Region,
    val snapOn: Boolean = GridConfig.SNAP_ON,
    val gridStepM: Double = defaultStep(units),
    val showLabels: Boolean = true,
    val reduceMotion: Boolean = false,
    val labelScale: LabelScale = LabelScale.NORMAL,
    val checklistMode: ChecklistMode = ChecklistMode.DAILY,
    val checklistLastDay: LocalDate? = null,
    val breakMinutes: Int = SafetyConfig.BREAK_DEFAULT_MIN,
    val dockFollow: Boolean = true,
    val fadeWalking: Boolean = true,
    /** The 3D preview in its own volume beside a narrow PlannerWindow (after Phase 8); off is the full window. */
    val gardenVolume: Boolean = false,
    /** The window tour ran to its end or was skipped, so it doesn't start by itself again. */
    val tourWindowDone: Boolean = false,
    /** The same for the garden's tour in the dock. */
    val tourGardenDone: Boolean = false,
) {
    val snap: SnapSettings get() = SnapSettings(snapOn, gridStepM)

    fun tourDone(tour: TourId): Boolean =
        when (tour) {
            TourId.WINDOW -> tourWindowDone
            TourId.GARDEN -> tourGardenDone
        }

    fun withTourDone(tour: TourId, done: Boolean): AppSettings =
        when (tour) {
            TourId.WINDOW -> copy(tourWindowDone = done)
            TourId.GARDEN -> copy(tourGardenDone = done)
        }

    /** A units change starts from that system's default step, because the choices differ (FR-24). */
    fun withUnits(next: UnitSystem): AppSettings = if (next == units) this else copy(units = next, gridStepM = defaultStep(next))

    /** The chosen step if it's one of [units]' choices, otherwise null. */
    fun withGridStep(stepM: Double): AppSettings? {
        val match = gridSteps(units).firstOrNull { abs(it - stepM) < STEP_EPSILON } ?: return null
        return copy(gridStepM = match)
    }

    companion object {
        private const val STEP_EPSILON = 1e-6

        fun defaultFor(country: String): AppSettings =
            AppSettings(units = Units.defaultFor(country), region = RegionDefaults.fromCountry(country))

        fun defaultStep(units: UnitSystem): Double = SnapSettings.defaultFor(units).stepM

        /** The four choices for a unit system, in meters (FR-24). */
        fun gridSteps(units: UnitSystem): List<Double> =
            when (units) {
                UnitSystem.METRIC -> GridConfig.STEPS_METRIC_M
                UnitSystem.IMPERIAL -> GridConfig.STEPS_IMPERIAL_FT.map { it * Units.METERS_PER_FOOT }
            }
    }
}
