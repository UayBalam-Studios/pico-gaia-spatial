package com.uaybalam.gaia.core.importing

import com.uaybalam.gaia.core.geo.GeoPoint

/**
 * CSV (FR-37): "," or ";", whichever splits the first line into more fields. A header naming lat/latitude/y and
 * lon/lng/long/longitude/x picks those columns; otherwise column 1 is the latitude and column 2 the longitude. Rows that
 * aren't numbers are skipped. With ";" a decimal comma reads as a point.
 */
object CsvReader {
    fun read(text: String): List<GeoPoint> {
        val lines = text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        if (lines.isEmpty()) return emptyList()
        val delimiter = if (lines[0].split(';').size > lines[0].split(',').size) ';' else ','
        val header = lines[0].split(delimiter).map(::clean)
        val latColumn = header.indexOfFirst { it.lowercase() in LAT_NAMES }
        val lonColumn = header.indexOfFirst { it.lowercase() in LON_NAMES }
        val named = latColumn >= 0 && lonColumn >= 0
        val (lat, lon) = if (named) latColumn to lonColumn else 0 to 1
        return lines.drop(if (named) 1 else 0).mapNotNull { line ->
            val fields = line.split(delimiter).map(::clean)
            val latitude = number(fields.getOrNull(lat), delimiter) ?: return@mapNotNull null
            val longitude = number(fields.getOrNull(lon), delimiter) ?: return@mapNotNull null
            GeoPoint(latitude, longitude)
        }
    }

    private fun clean(field: String): String = field.trim().trim('"', '\'').trim()

    private fun number(field: String?, delimiter: Char): Double? =
        field?.let { if (delimiter == ';') it.replace(',', '.') else it }?.toDoubleOrNull()

    private val LAT_NAMES = setOf("lat", "latitude", "y")
    private val LON_NAMES = setOf("lon", "lng", "long", "longitude", "x")
}
