package com.uaybalam.gaia.core.sun

import kotlin.math.roundToInt

/** What the Sun panel's readout says (UI-21), in whole degrees. */
sealed interface SunReadout {
    data object Below : SunReadout

    data class East(val fromNorthDeg: Int, val upDeg: Int) : SunReadout

    data class West(val fromNorthDeg: Int, val upDeg: Int) : SunReadout

    companion object {
        fun of(sun: SunAngles): SunReadout {
            val up = sun.elevationDeg.roundToInt()
            return when {
                sun.elevationDeg <= 0.0 -> Below
                sun.azimuthDeg <= HALF_TURN -> East(sun.azimuthDeg.roundToInt(), up)
                else -> West((FULL_TURN - sun.azimuthDeg).roundToInt(), up)
            }
        }

        private const val HALF_TURN = 180.0
        private const val FULL_TURN = 360.0
    }
}
