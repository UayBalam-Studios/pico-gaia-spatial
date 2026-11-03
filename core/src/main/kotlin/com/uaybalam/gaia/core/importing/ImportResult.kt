package com.uaybalam.gaia.core.importing

import com.uaybalam.gaia.core.geo.GeoPoint
import com.uaybalam.gaia.core.geom.Vec2

/** The boundary file formats (FR-37). [evt] is what `boundary_parsed format` prints. */
enum class ImportFormat(val evt: String) { KML("KML"), GEOJSON("GeoJSON"), GPX("GPX"), CSV("CSV") }

/** Why a boundary couldn't be imported (F13's texts). */
enum class ImportError { NO_POLYGON, SELF_INTERSECTS, TOO_LARGE, TOO_SMALL, UNREADABLE }

sealed interface ImportResult {
    /**
     * A boundary ready to preview: [vertices] in plan meters, positive and centered where it will go; [origin] is the file's
     * location (FR-37's projection origin); [points] counts the vertices after clean-up and simplification.
     */
    data class Ok(val format: ImportFormat, val vertices: List<Vec2>, val origin: GeoPoint, val points: Int, val areaM2: Double) : ImportResult

    data class Failed(val error: ImportError, val format: ImportFormat?) : ImportResult
}

/** A reader found nothing it could use, or the text isn't what its format says (`UNREADABLE`). */
class UnreadableFile(message: String) : Exception(message)
