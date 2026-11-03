package com.uaybalam.gaia.core.importing

import com.uaybalam.gaia.core.geo.GeoPoint

/**
 * KML (FR-37): the `<coordinates>` of the first `<Polygon>`'s `<outerBoundaryIs>`, else of the first `<LinearRing>`, else of
 * the first `<LineString>`; tuples `lon,lat[,alt]` separated by whitespace. Regular expressions on the text, so no XML
 * entity or DTD is ever processed.
 */
object KmlReader {
    fun read(text: String): List<GeoPoint> {
        val coordinates =
            POLYGON.find(text)?.value?.let { polygon -> OUTER.find(polygon)?.value?.let(::coordinatesIn) }
                ?: RING.find(text)?.value?.let(::coordinatesIn)
                ?: LINE.find(text)?.value?.let(::coordinatesIn)
                ?: return emptyList()
        return coordinates.trim().split(WHITESPACE).filter { it.isNotEmpty() }.mapNotNull { tuple ->
            val parts = tuple.split(',')
            if (parts.size < 2) return@mapNotNull null
            val lon = parts[0].toDoubleOrNull() ?: return@mapNotNull null
            val lat = parts[1].toDoubleOrNull() ?: return@mapNotNull null
            GeoPoint(lat, lon)
        }
    }

    private fun coordinatesIn(block: String): String? = COORDINATES.find(block)?.groupValues?.get(1)

    private val OPTIONS = setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
    private val POLYGON = Regex("<Polygon\\b.*?</Polygon>", OPTIONS)
    private val OUTER = Regex("<outerBoundaryIs\\b.*?</outerBoundaryIs>", OPTIONS)
    private val RING = Regex("<LinearRing\\b.*?</LinearRing>", OPTIONS)
    private val LINE = Regex("<LineString\\b.*?</LineString>", OPTIONS)
    private val COORDINATES = Regex("<coordinates>(.*?)</coordinates>", OPTIONS)
    private val WHITESPACE = Regex("\\s+")
}
