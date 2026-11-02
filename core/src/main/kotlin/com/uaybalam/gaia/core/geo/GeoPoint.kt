package com.uaybalam.gaia.core.geo

import kotlin.math.abs

/** A latitude and longitude in degrees (D-23): typed or imported, used only for the sun. */
data class GeoPoint(val lat: Double, val lon: Double) {
    companion object {
        private const val MAX_LAT_DEG = 90.0
        private const val MAX_LON_DEG = 180.0

        /** What a user typed: "," or "." as the separator and either minus sign. Null if it isn't a place on Earth. */
        fun parse(lat: String, lon: String): GeoPoint? {
            val latitude = number(lat) ?: return null
            val longitude = number(lon) ?: return null
            return GeoPoint(latitude, longitude).takeIf { it.inRange }
        }

        private fun number(text: String): Double? = text.trim().replace(',', '.').replace('−', '-').toDoubleOrNull()
    }

    val inRange: Boolean get() = abs(lat) <= MAX_LAT_DEG && abs(lon) <= MAX_LON_DEG
}
