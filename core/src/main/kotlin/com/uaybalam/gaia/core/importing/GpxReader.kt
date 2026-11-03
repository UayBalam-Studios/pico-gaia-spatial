package com.uaybalam.gaia.core.importing

import com.uaybalam.gaia.core.geo.GeoPoint

/** GPX (FR-37): every `<trkpt lat lon>` of the first `<trk>`, else every `<rtept>`, else every `<wpt>`. Regular expressions only. */
object GpxReader {
    fun read(text: String): List<GeoPoint> {
        val track = TRACK.find(text)?.value
        val fromTrack = track?.let { pointsIn(it, "trkpt") }.orEmpty()
        if (fromTrack.isNotEmpty()) return fromTrack
        val route = pointsIn(text, "rtept")
        return route.ifEmpty { pointsIn(text, "wpt") }
    }

    private fun pointsIn(text: String, tag: String): List<GeoPoint> =
        Regex("<$tag\\b([^>]*)>", RegexOption.IGNORE_CASE).findAll(text).mapNotNull { match ->
            val attributes = match.groupValues[1]
            val lat = attribute(attributes, "lat") ?: return@mapNotNull null
            val lon = attribute(attributes, "lon") ?: return@mapNotNull null
            GeoPoint(lat, lon)
        }.toList()

    private fun attribute(attributes: String, name: String): Double? =
        Regex("\\b$name\\s*=\\s*[\"']([^\"']*)[\"']", RegexOption.IGNORE_CASE).find(attributes)?.groupValues?.get(1)?.trim()?.toDoubleOrNull()

    private val TRACK = Regex("<trk\\b.*?</trk>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
}
