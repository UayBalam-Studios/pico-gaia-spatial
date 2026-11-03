package com.uaybalam.gaia.core.editor

import com.uaybalam.gaia.core.config.PlacementConfig
import com.uaybalam.gaia.core.config.PlotConfig
import com.uaybalam.gaia.core.garden.AlignMath
import com.uaybalam.gaia.core.geo.GeoPoint
import com.uaybalam.gaia.core.geom.Polygon
import com.uaybalam.gaia.core.geom.PolygonOps
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.geom.edgeEnd
import com.uaybalam.gaia.core.log.Evt
import com.uaybalam.gaia.core.plan.ImportInfo
import com.uaybalam.gaia.core.plan.North
import com.uaybalam.gaia.core.plan.NorthSource
import com.uaybalam.gaia.core.plan.Plot
import com.uaybalam.gaia.core.plan.PlotShape
import com.uaybalam.gaia.core.plan.PlotSource
import com.uaybalam.gaia.core.plan.Rejection
import kotlin.math.abs

/** A boundary edit's answer: the new plot, or why it was refused. */
sealed interface BoundaryEdit {
    data class Done(val plot: Plot, val events: List<Evt> = emptyList()) : BoundaryEdit

    data class Refused(val rejection: Rejection) : BoundaryEdit
}

/**
 * Boundary editing (FR-16), pure. Vertex edits and `setBoundary` must leave a valid boundary (FR-15). Indices are 0-based: edge i
 * runs from vertex i to vertex i + 1, wrapping.
 */
object BoundaryEditor {
    /** Why [vertices] can't be a boundary, or null when they can (FR-15). */
    fun problemWith(vertices: List<Vec2>): Rejection? {
        if (vertices.size < PlotConfig.MIN_VERTICES) return Rejection.BOUNDARY_TOO_FEW
        if (vertices.size > PlotConfig.MAX_VERTICES) return Rejection.BOUNDARY_TOO_MANY
        if (vertices.any { abs(it.x) > PlacementConfig.MAX_COORD_M || abs(it.z) > PlacementConfig.MAX_COORD_M }) {
            return Rejection.OUT_OF_RANGE
        }
        if (!PolygonOps.isSimple(vertices)) return Rejection.BOUNDARY_SELF_INTERSECTS
        val polygon = Polygon(vertices)
        val bounds = polygon.bounds()
        if (polygon.area() < PlotConfig.MIN_AREA_M2) return Rejection.BOUNDARY_TOO_SMALL
        if (bounds.width < PlotConfig.MIN_SIDE_M || bounds.depth < PlotConfig.MIN_SIDE_M) return Rejection.BOUNDARY_TOO_SMALL
        if (bounds.width > PlotConfig.MAX_SIDE_M || bounds.depth > PlotConfig.MAX_SIDE_M) return Rejection.BOUNDARY_TOO_LARGE
        return null
    }

    /** A [w] × [d] rectangle, centered where the boundary is or on the plan origin, in D-07 order. */
    fun setRect(plot: Plot, w: Double, d: Double, source: PlotSource = PlotSource.TYPED): BoundaryEdit {
        val width = Snap.snap(w, PlotConfig.RECT_ROUND_M)
        val depth = Snap.snap(d, PlotConfig.RECT_ROUND_M)
        if (width < PlotConfig.MIN_SIDE_M || depth < PlotConfig.MIN_SIDE_M) return BoundaryEdit.Refused(Rejection.BOUNDARY_TOO_SMALL)
        if (width > PlotConfig.MAX_SIDE_M || depth > PlotConfig.MAX_SIDE_M) return BoundaryEdit.Refused(Rejection.BOUNDARY_TOO_LARGE)
        val center = centerOf(plot)
        val vertices =
            listOf(
                Vec2(center.x - width / 2, center.z - depth / 2),
                Vec2(center.x + width / 2, center.z - depth / 2),
                Vec2(center.x + width / 2, center.z + depth / 2),
                Vec2(center.x - width / 2, center.z + depth / 2),
            )
        problemWith(vertices)?.let { return BoundaryEdit.Refused(it) }
        return BoundaryEdit.Done(plot.copy(vertices = vertices, shape = PlotShape.RECT, source = source, importInfo = null))
    }

    /** A walked boundary (FR-17), put in the D-07 orientation. */
    fun setBoundary(plot: Plot, vertices: List<Vec2>): BoundaryEdit {
        problemWith(vertices)?.let { return BoundaryEdit.Refused(it) }
        val ring = PolygonOps.normalize(vertices)
        return BoundaryEdit.Done(plot.copy(vertices = ring, shape = PlotShape.POLYGON, source = PlotSource.WALKED, importInfo = null))
    }

    /** Coordinates snap to absolute multiples of [snapM]. */
    fun moveVertex(plot: Plot, i: Int, x: Double, z: Double, snapM: Double): BoundaryEdit =
        onVertex(plot, i) { vertices ->
            vertices.mapIndexed { index, v -> if (index == i) Vec2(Snap.snap(x, snapM), Snap.snap(z, snapM)) else v }
        }

    /** A corner at the edge's midpoint (0.01 m), after the edge's start vertex. */
    fun insertVertex(plot: Plot, edge: Int): BoundaryEdit =
        onVertex(plot, edge) { vertices ->
            val middle = (vertices[edge] + vertices.edgeEnd(edge)) * HALF
            vertices.toMutableList().apply { add(edge + 1, Snap.rounded(middle)) }
        }

    fun deleteVertex(plot: Plot, i: Int): BoundaryEdit =
        onVertex(plot, i) { vertices -> vertices.filterIndexed { index, _ -> index != i } }

    /** Vertex edge + 1 moves along the direction from vertex edge, so the side becomes [length]. No other vertex moves. */
    fun setEdgeLength(plot: Plot, edge: Int, length: Double): BoundaryEdit {
        if (length < PlotConfig.MIN_EDGE_M) return BoundaryEdit.Refused(Rejection.BOUNDARY_TOO_SMALL)
        if (length > PlotConfig.MAX_EDGE_M) return BoundaryEdit.Refused(Rejection.BOUNDARY_TOO_LARGE)
        return onVertex(plot, edge) { vertices ->
            val start = vertices[edge]
            val end = vertices.edgeEnd(edge)
            val moved = start + (end - start) * (length / start.distanceTo(end))
            val target = (edge + 1) % vertices.size
            vertices.mapIndexed { index, v -> if (index == target) moved else v }
        }
    }

    /** Every vertex v → (tx, tz) + R(ψ)·v (FR-16); shape and source stay. An imported north turns with it. */
    fun transform(plot: Plot, psiDeg: Double, tx: Double, tz: Double): BoundaryEdit {
        if (!plot.hasBoundary) return BoundaryEdit.Refused(Rejection.NO_BOUNDARY)
        val moved = plot.vertices.map { Vec2(tx, tz) + AlignMath.rotate(psiDeg, it) }
        val north = plot.northBearingDeg
        if (plot.northSource != NorthSource.IMPORTED || north == null) return BoundaryEdit.Done(plot.copy(vertices = moved))
        return BoundaryEdit.Done(plot.copy(vertices = moved, northBearingDeg = North.normalized(north - psiDeg)))
    }

    /** No vertices, shape NONE, source NONE, no import info; north and location belong to the plot, not its outline. */
    /** An imported boundary (FR-37) with where it came from, its location, and north 0 from the import. */
    fun replace(plot: Plot, vertices: List<Vec2>, info: ImportInfo, location: GeoPoint): BoundaryEdit {
        problemWith(vertices)?.let { return BoundaryEdit.Refused(it) }
        return BoundaryEdit.Done(
            plot.copy(
                vertices = PolygonOps.normalize(vertices),
                shape = PlotShape.POLYGON,
                source = PlotSource.IMPORTED,
                importInfo = info,
                location = location,
                northBearingDeg = 0.0,
                northSource = NorthSource.IMPORTED,
            ),
        )
    }

    fun clear(plot: Plot): Plot = plot.copy(vertices = emptyList(), shape = PlotShape.NONE, source = PlotSource.NONE, importInfo = null)

    private fun centerOf(plot: Plot): Vec2 {
        if (!plot.hasBoundary) return Vec2.ZERO
        val bounds = Polygon(plot.vertices).bounds()
        return Vec2((bounds.minX + bounds.maxX) * HALF, (bounds.minZ + bounds.maxZ) * HALF)
    }

    /** The checks every vertex and edge action shares; these make the shape POLYGON and the source EDITED. */
    private fun onVertex(plot: Plot, index: Int, change: (List<Vec2>) -> List<Vec2>): BoundaryEdit {
        if (!plot.hasBoundary) return BoundaryEdit.Refused(Rejection.NO_BOUNDARY)
        if (index !in plot.vertices.indices) return BoundaryEdit.Refused(Rejection.NOT_FOUND)
        val changed = change(plot.vertices)
        problemWith(changed)?.let { return BoundaryEdit.Refused(it) }
        return BoundaryEdit.Done(plot.copy(vertices = PolygonOps.normalize(changed), shape = PlotShape.POLYGON, source = PlotSource.EDITED))
    }

    private const val HALF = 0.5
}
