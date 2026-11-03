package com.uaybalam.gaia.core.importing

import com.uaybalam.gaia.core.config.ImportConfig
import com.uaybalam.gaia.core.config.PlotConfig
import com.uaybalam.gaia.core.editor.BoundaryEditor
import com.uaybalam.gaia.core.geo.GeoPoint
import com.uaybalam.gaia.core.geo.GeoProjection
import com.uaybalam.gaia.core.geo.Simplify
import com.uaybalam.gaia.core.geom.Polygon
import com.uaybalam.gaia.core.geom.PolygonOps
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.plan.Rejection
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import kotlin.math.abs

/**
 * FR-37's boundary import, pure: read the format, drop a closing point, project, merge near points, simplify, validate
 * (FR-15), orient, and center on the current boundary's centroid (or the plan origin).
 */
object BoundaryParser {
    fun parse(bytes: ByteArray, fileName: String, current: List<Vec2>): ImportResult {
        if (bytes.size > ImportConfig.MAX_BYTES) return ImportResult.Failed(ImportError.UNREADABLE, null)
        val text = decode(bytes) ?: return ImportResult.Failed(ImportError.UNREADABLE, null)
        val format = formatOf(fileName, text)
        val points =
            try {
                read(format, text)
            } catch (e: UnreadableFile) {
                return ImportResult.Failed(ImportError.UNREADABLE, format)
            }
        val open = dropClosingPoint(points)
        if (open.size < MIN_POINTS) return ImportResult.Failed(ImportError.NO_POLYGON, format)
        val projected = GeoProjection.project(open)
        val merged = merged(projected.points)
        if (merged.size < MIN_POINTS) return ImportResult.Failed(ImportError.NO_POLYGON, format)
        val simplified = Simplify.ring(merged)
        shapeProblem(simplified)?.let { return ImportResult.Failed(it, format) }
        val ring = PolygonOps.normalize(simplified)
        val placed = centered(ring, current)
        BoundaryEditor.problemWith(placed)?.let { return ImportResult.Failed(errorOf(it), format) }
        return ImportResult.Ok(format, placed, projected.origin, placed.size, Polygon(placed).area())
    }

    /** By extension, else by content: `<kml`, `<gpx`, a leading `{`, otherwise CSV. */
    fun formatOf(fileName: String, text: String): ImportFormat {
        val name = fileName.lowercase()
        return when {
            name.endsWith(".kml") -> ImportFormat.KML
            name.endsWith(".geojson") || name.endsWith(".json") -> ImportFormat.GEOJSON
            name.endsWith(".gpx") -> ImportFormat.GPX
            name.endsWith(".csv") -> ImportFormat.CSV
            text.contains("<kml", ignoreCase = true) -> ImportFormat.KML
            text.contains("<gpx", ignoreCase = true) -> ImportFormat.GPX
            text.trimStart().startsWith("{") -> ImportFormat.GEOJSON
            else -> ImportFormat.CSV
        }
    }

    private fun read(format: ImportFormat, text: String): List<GeoPoint> =
        when (format) {
            ImportFormat.KML -> KmlReader.read(text)
            ImportFormat.GEOJSON -> GeoJsonReader.read(text)
            ImportFormat.GPX -> GpxReader.read(text)
            ImportFormat.CSV -> CsvReader.read(text)
        }.filter { it.inRange }

    /** UTF-8, with a byte-order mark allowed; null when the bytes aren't text. */
    private fun decode(bytes: ByteArray): String? =
        try {
            val decoder = Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
            decoder.decode(ByteBuffer.wrap(bytes)).toString().removePrefix(BOM)
        } catch (e: CharacterCodingException) {
            null
        }

    /** A last point equal to the first (within `CLOSE_EPS_DEG` on both axes) only closes the ring. */
    private fun dropClosingPoint(points: List<GeoPoint>): List<GeoPoint> {
        if (points.size < 2) return points
        val first = points.first()
        val last = points.last()
        val closes = abs(first.lat - last.lat) <= ImportConfig.CLOSE_EPS_DEG && abs(first.lon - last.lon) <= ImportConfig.CLOSE_EPS_DEG
        return if (closes) points.dropLast(1) else points
    }

    /** Consecutive points closer than `MERGE_M` merge, and a last point that close to the first is dropped. */
    private fun merged(points: List<Vec2>): List<Vec2> {
        val kept = ArrayList<Vec2>()
        for (p in points) {
            if (kept.isEmpty() || kept.last().distanceTo(p) >= ImportConfig.MERGE_M) kept += p
        }
        while (kept.size > 1 && kept.last().distanceTo(kept.first()) < ImportConfig.MERGE_M) kept.removeAt(kept.size - 1)
        return kept
    }

    /** FR-15 on the shape itself, before it's moved: crossing, then size. */
    private fun shapeProblem(ring: List<Vec2>): ImportError? {
        if (!PolygonOps.isSimple(ring)) return ImportError.SELF_INTERSECTS
        val polygon = Polygon(ring)
        val bounds = polygon.bounds()
        if (bounds.width > PlotConfig.MAX_SIDE_M || bounds.depth > PlotConfig.MAX_SIDE_M) return ImportError.TOO_LARGE
        if (polygon.area() < PlotConfig.MIN_AREA_M2 || bounds.width < PlotConfig.MIN_SIDE_M || bounds.depth < PlotConfig.MIN_SIDE_M) {
            return ImportError.TOO_SMALL
        }
        return null
    }

    /** Moved so its centroid sits on the current boundary's centroid, or on the plan origin without one. */
    private fun centered(ring: List<Vec2>, current: List<Vec2>): List<Vec2> {
        val target = if (current.size >= MIN_POINTS) Polygon(current).centroid() else Vec2.ZERO
        val shift = target - Polygon(ring).centroid()
        return ring.map { it + shift }
    }

    private fun errorOf(rejection: Rejection): ImportError =
        when (rejection) {
            Rejection.BOUNDARY_SELF_INTERSECTS -> ImportError.SELF_INTERSECTS
            Rejection.BOUNDARY_TOO_SMALL -> ImportError.TOO_SMALL
            Rejection.BOUNDARY_TOO_FEW -> ImportError.NO_POLYGON
            else -> ImportError.TOO_LARGE
        }

    private const val MIN_POINTS = 3
    private const val BOM = "﻿"
}
