package com.uaybalam.gaia.core.editor

import com.uaybalam.gaia.core.config.GridConfig
import com.uaybalam.gaia.core.config.PlacementConfig
import com.uaybalam.gaia.core.garden.AlignMath
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.units.UnitSystem
import com.uaybalam.gaia.core.units.Units
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sign

/** "Snap to grid" and its step in meters (FR-24). Settings store them from Phase 3. */
data class SnapSettings(val on: Boolean = GridConfig.SNAP_ON, val stepM: Double = GridConfig.STEP_METRIC_M) {
    companion object {
        fun defaultFor(units: UnitSystem): SnapSettings =
            SnapSettings(
                stepM =
                    when (units) {
                        UnitSystem.METRIC -> GridConfig.STEP_METRIC_M
                        UnitSystem.IMPERIAL -> GridConfig.STEP_IMPERIAL_FT * Units.METERS_PER_FOOT
                    },
            )
    }
}

/** Grid snapping from the plan origin (FR-24), along the site frame's axes: [psi0Deg] is 0 without a boundary (FR-42). */
object Snap {
    /** round(value / step) · step, half away from zero. */
    fun snap(value: Double, step: Double): Double = sign(value) * floor(abs(value) / step + HALF) * step + 0.0

    /** A position to the grid, or to 0.01 m with snapping off (D-13). */
    fun point(p: Vec2, settings: SnapSettings, psi0Deg: Double = 0.0): Vec2 {
        if (!settings.on) return rounded(p)
        val q = AlignMath.rotate(-psi0Deg, p)
        return AlignMath.rotate(psi0Deg, Vec2(snap(q.x, settings.stepM), snap(q.z, settings.stepM)))
    }

    /** A position to 0.01 m. */
    fun rounded(p: Vec2): Vec2 = Vec2(snap(p.x, PlacementConfig.COORD_ROUND_M), snap(p.z, PlacementConfig.COORD_ROUND_M))

    /** The ground grid's line spacing while placing (FR-24). */
    fun lineStep(stepM: Double): Double = max(stepM, GridConfig.MIN_LINE_STEP_M)

    private const val HALF = 0.5
}
