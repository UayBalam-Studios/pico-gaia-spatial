package com.uaybalam.gaia.core.map

import com.uaybalam.gaia.core.config.MapConfig
import com.uaybalam.gaia.core.units.UnitSystem
import com.uaybalam.gaia.core.units.Units
import java.util.Locale

/** A scale bar (FR-32): [value] in the plan's units, [length] long on the canvas, and its text ("2 m", "10 ft"). */
data class ScaleBarSpec(val value: Double, val units: UnitSystem, val length: Double) {
    val text: String
        get() =
            when (units) {
                UnitSystem.METRIC -> "${number(value)} m"
                UnitSystem.IMPERIAL -> "${number(value)} ft"
            }

    private fun number(v: Double): String = if (v == Math.rint(v)) v.toLong().toString() else String.format(Locale.US, "%.1f", v)
}

/** FR-32's ScaleBar, pure. */
object ScaleBar {
    /** The longest step that fits in [max] canvas units at [scale] units per meter; the shortest if none does. */
    fun pick(scale: Double, units: UnitSystem, max: Double = MapConfig.SCALE_BAR_MAX_DP): ScaleBarSpec {
        val steps = if (units == UnitSystem.METRIC) MapConfig.SCALE_STEPS_M else MapConfig.SCALE_STEPS_FT
        val metersPerStep = if (units == UnitSystem.METRIC) 1.0 else Units.METERS_PER_FOOT
        val value = steps.lastOrNull { it * metersPerStep * scale <= max } ?: steps.first()
        return ScaleBarSpec(value, units, value * metersPerStep * scale)
    }
}
