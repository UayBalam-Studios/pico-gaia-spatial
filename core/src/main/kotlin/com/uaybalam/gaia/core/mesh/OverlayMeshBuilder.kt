package com.uaybalam.gaia.core.mesh

import com.uaybalam.gaia.core.config.MeasureConfig
import com.uaybalam.gaia.core.config.OverlayConfig
import com.uaybalam.gaia.core.geom.Obb
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.mesh.BoxMeshBuilder.box
import com.uaybalam.gaia.core.plan.Measurement
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Flat overlays on the ground (§6.2, SP-05): grid lines, discs, ribbons and dashed lines. Every vertex sits at height
 * [y] with its normal up, and triangles run counterclockwise seen from above. Pure, so they build off the main thread.
 */
object OverlayMeshBuilder {
    /** A square grid centered on ([centerX], [centerZ]), half-size [halfSize], with lines every [step] each way. */
    fun grid(centerX: Double, centerZ: Double, halfSize: Double, step: Double, lineWidth: Double, y: Double): MeshData {
        val linesPerAxis = (2 * halfSize / step + LINE_ROUNDING).toInt() + 1
        val writer = MeshWriter(linesPerAxis * 2 * QUAD_VERTICES, linesPerAxis * 2 * QUAD_TRIANGLES)
        for (i in 0 until linesPerAxis) {
            val offset = -halfSize + i * step
            writer.quadAlong(centerX + offset, centerZ - halfSize, centerX + offset, centerZ + halfSize, lineWidth, y)
            writer.quadAlong(centerX - halfSize, centerZ + offset, centerX + halfSize, centerZ + offset, lineWidth, y)
        }
        return writer.build()
    }

    /**
     * Grid lines at whole multiples of [step] from the origin, within [halfSize] of ([centerX], [centerZ]), so they line
     * up with the snap points (FR-24).
     */
    fun alignedGrid(centerX: Double, centerZ: Double, halfSize: Double, step: Double, lineWidth: Double, y: Double): MeshData {
        val xFirst = ceil((centerX - halfSize) / step).toInt()
        val xLast = floor((centerX + halfSize) / step).toInt()
        val zFirst = ceil((centerZ - halfSize) / step).toInt()
        val zLast = floor((centerZ + halfSize) / step).toInt()
        val lines = (xLast - xFirst + 1).coerceAtLeast(0) + (zLast - zFirst + 1).coerceAtLeast(0)
        val writer = MeshWriter(lines * QUAD_VERTICES, lines * QUAD_TRIANGLES)
        for (i in xFirst..xLast) {
            writer.quadAlong(i * step, centerZ - halfSize, i * step, centerZ + halfSize, lineWidth, y)
        }
        for (i in zFirst..zLast) {
            writer.quadAlong(centerX - halfSize, i * step, centerX + halfSize, i * step, lineWidth, y)
        }
        return writer.build()
    }

    /**
     * Grid lines at whole multiples of [step] from the origin, kept inside [polygon] (any simple polygon, in the grid's own frame), so
     * the grid stops at the garden's bounds and still lines up with the snap points (2026-11-27). With more than [maxLinesPerAxis]
     * lines across, only every second, third … line shows.
     */
    fun clippedGrid(polygon: List<Vec2>, step: Double, lineWidth: Double, y: Double, maxLinesPerAxis: Int): MeshData {
        val segments = gridSegments(polygon, step, maxLinesPerAxis)
        val writer = MeshWriter(segments.size * QUAD_VERTICES, segments.size * QUAD_TRIANGLES)
        for ((a, b) in segments) writer.quadAlong(a.x, a.z, b.x, b.z, lineWidth, y)
        return writer.build()
    }

    /** [clippedGrid]'s segments: each grid line's stretches inside [polygon], by the even-odd rule. */
    fun gridSegments(polygon: List<Vec2>, step: Double, maxLinesPerAxis: Int): List<Pair<Vec2, Vec2>> {
        if (polygon.size < MIN_POLYGON || step <= 0.0) return emptyList()
        val minX = polygon.minOf { it.x }
        val maxX = polygon.maxOf { it.x }
        val minZ = polygon.minOf { it.z }
        val maxZ = polygon.maxOf { it.z }
        val across = maxOf(maxX - minX, maxZ - minZ) / step
        val every = if (across > maxLinesPerAxis) ceil(across / maxLinesPerAxis).toInt() else 1
        val lineStep = step * every
        val out = ArrayList<Pair<Vec2, Vec2>>()
        val hits = ArrayList<Double>()
        for (i in ceil(minX / lineStep).toInt()..floor(maxX / lineStep).toInt()) {
            val x = i * lineStep
            crossings(polygon, x, alongX = true, hits)
            for (k in 0 until hits.size - 1 step 2) out += Vec2(x, hits[k]) to Vec2(x, hits[k + 1])
        }
        for (i in ceil(minZ / lineStep).toInt()..floor(maxZ / lineStep).toInt()) {
            val z = i * lineStep
            crossings(polygon, z, alongX = false, hits)
            for (k in 0 until hits.size - 1 step 2) out += Vec2(hits[k], z) to Vec2(hits[k + 1], z)
        }
        return out
    }

    /**
     * Where the line x = [at] (or z = [at]) crosses the polygon's edges, sorted into [into]. Each edge counts from its first end and
     * not its second, so a line through a corner crosses once.
     */
    private fun crossings(polygon: List<Vec2>, at: Double, alongX: Boolean, into: ArrayList<Double>) {
        into.clear()
        for (i in polygon.indices) {
            val a = polygon[i]
            val b = polygon[(i + 1) % polygon.size]
            val a0 = if (alongX) a.x else a.z
            val b0 = if (alongX) b.x else b.z
            if ((a0 <= at && at < b0) || (b0 <= at && at < a0)) {
                val a1 = if (alongX) a.z else a.x
                val b1 = if (alongX) b.z else b.x
                into += a1 + (at - a0) * (b1 - a1) / (b0 - a0)
            }
        }
        into.sort()
    }

    /** A flat ring as a strip: [segments] quads between [innerRadius] and [outerRadius] (SP-04's selection ring). */
    fun ring(centerX: Double, centerZ: Double, outerRadius: Double, innerRadius: Double, segments: Int, y: Double): MeshData {
        val writer = MeshWriter(segments * 2, segments * QUAD_TRIANGLES)
        for (i in 0 until segments) {
            val angle = 2 * PI * i / segments
            val c = cos(angle)
            val s = sin(angle)
            writer.vertex(centerX + outerRadius * c, y, centerZ + outerRadius * s, 0.0, 1.0, 0.0, HALF + HALF * c, HALF + HALF * s)
            writer.vertex(centerX + innerRadius * c, y, centerZ + innerRadius * s, 0.0, 1.0, 0.0, HALF, HALF)
        }
        for (i in 0 until segments) {
            val outer = i * 2
            val inner = outer + 1
            val nextOuter = (i + 1) % segments * 2
            val nextInner = nextOuter + 1
            writer.triangle(outer, inner, nextInner)
            writer.triangle(outer, nextInner, nextOuter)
        }
        return writer.build()
    }

    /** A footprint's outline: 4 strips, [width] wide, centered on its edges (SP-04). */
    fun outline(footprint: Obb, width: Double, y: Double): MeshData {
        val writer = MeshWriter(OUTLINE_SIDES * QUAD_VERTICES, OUTLINE_SIDES * QUAD_TRIANGLES)
        val corners = footprint.corners()
        for (i in corners.indices) {
            val a = corners[i]
            val b = corners[(i + 1) % corners.size]
            val along = (b - a) * (width / 2 / (b - a).length())
            val from = a - along
            val to = b + along
            writer.quadAlong(from.x, from.z, to.x, to.z, width, y)
        }
        return writer.build()
    }

    /** Filled footprints in one mesh: 2 triangles each (§6.2's contact shadows). */
    fun footprints(footprints: List<Obb>, y: Double): MeshData {
        val writer = MeshWriter(footprints.size * QUAD_VERTICES, footprints.size * QUAD_TRIANGLES)
        for (footprint in footprints) {
            val corners = footprint.corners()
            val first = writer.vertex(corners[0].x, y, corners[0].z, 0.0, 1.0, 0.0, 0.0, 0.0)
            writer.vertex(corners[3].x, y, corners[3].z, 0.0, 1.0, 0.0, 0.0, 1.0)
            writer.vertex(corners[2].x, y, corners[2].z, 0.0, 1.0, 0.0, 1.0, 1.0)
            writer.vertex(corners[1].x, y, corners[1].z, 0.0, 1.0, 0.0, 1.0, 0.0)
            writer.triangle(first, first + 1, first + 2)
            writer.triangle(first, first + 2, first + 3)
        }
        return writer.build()
    }

    /** Filled convex [polygons] in one mesh, each in the D-07 orientation (§6.2's sun shadows). */
    fun convex(polygons: List<List<Vec2>>, y: Double): MeshData {
        val writer = MeshWriter(polygons.sumOf { it.size }, polygons.sumOf { (it.size - 2).coerceAtLeast(0) })
        for (polygon in polygons) {
            if (polygon.size < MIN_POLYGON) continue
            val first = writer.vertex(polygon[0].x, y, polygon[0].z, 0.0, 1.0, 0.0, 0.0, 0.0)
            for (i in polygon.size - 1 downTo 1) writer.vertex(polygon[i].x, y, polygon[i].z, 0.0, 1.0, 0.0, 0.0, 0.0)
            for (i in 1 until polygon.size - 1) writer.triangle(first, first + i, first + i + 1)
        }
        return writer.build()
    }

    /** A straight strip from (ax, az) to (bx, bz): 2 triangles, [width] wide. */
    fun ribbon(ax: Double, az: Double, bx: Double, bz: Double, width: Double, y: Double): MeshData {
        val writer = MeshWriter(QUAD_VERTICES, QUAD_TRIANGLES)
        writer.quadAlong(ax, az, bx, bz, width, y)
        return writer.build()
    }

    /** A filled disc as a fan: [segments] triangles around a center vertex. */
    fun disc(centerX: Double, centerZ: Double, radius: Double, segments: Int, y: Double): MeshData {
        val writer = MeshWriter(segments + 1, segments)
        val center = writer.vertex(centerX, y, centerZ, 0.0, 1.0, 0.0, HALF, HALF)
        val first = center + 1
        for (i in 0 until segments) {
            // Increasing angle turns from +X toward +Z, which is clockwise seen from above.
            val angle = 2 * PI * i / segments
            val c = cos(angle)
            val s = sin(angle)
            writer.vertex(centerX + radius * c, y, centerZ + radius * s, 0.0, 1.0, 0.0, HALF + HALF * c, HALF + HALF * s)
        }
        for (i in 0 until segments) {
            writer.triangle(center, first + (i + 1) % segments, first + i)
        }
        return writer.build()
    }

    /** A dashed line: [dash] on, [gap] off, starting with a dash and ending at (bx, bz). A dash past the end is cut. */
    fun dashedLine(ax: Double, az: Double, bx: Double, bz: Double, width: Double, dash: Double, gap: Double, y: Double): MeshData {
        val length = hypot(bx - ax, bz - az)
        val period = dash + gap
        val maxDashes = ceil(length / period).toInt().coerceAtLeast(1)
        val writer = MeshWriter(maxDashes * QUAD_VERTICES, maxDashes * QUAD_TRIANGLES)
        writer.dashesAlong(ax, az, bx, bz, width, dash, gap, y)
        return writer.build()
    }

    private fun MeshWriter.dashesAlong(ax: Double, az: Double, bx: Double, bz: Double, width: Double, dash: Double, gap: Double, y: Double) {
        val length = hypot(bx - ax, bz - az)
        if (length == 0.0) return
        val ux = (bx - ax) / length
        val uz = (bz - az) / length
        var start = 0.0
        while (start < length - END_EPSILON) {
            val end = minOf(start + dash, length)
            quadAlong(ax + ux * start, az + uz * start, ax + ux * end, az + uz * end, width, y)
            start += dash + gap
        }
    }

    private fun MeshWriter.discAt(at: Vec2, radius: Double, segments: Int, y: Double) {
        val center = vertex(at.x, y, at.z, 0.0, 1.0, 0.0, HALF, HALF)
        val first = center + 1
        for (i in 0 until segments) {
            val angle = 2 * PI * i / segments
            vertex(at.x + radius * cos(angle), y, at.z + radius * sin(angle), 0.0, 1.0, 0.0, HALF, HALF)
        }
        for (i in 0 until segments) triangle(center, first + (i + 1) % segments, first + i)
    }

    /** A low-poly sphere; each quad runs counterclockwise seen from outside. */
    private fun MeshWriter.sphereAt(x: Double, y: Double, z: Double, radius: Double) {
        var first = 0
        for (ring in 0..PIN_SPHERE_RINGS) {
            val theta = PI * ring / PIN_SPHERE_RINGS
            for (segment in 0..PIN_SPHERE_SEGMENTS) {
                val phi = 2 * PI * segment / PIN_SPHERE_SEGMENTS
                val nx = sin(theta) * cos(phi)
                val ny = cos(theta)
                val nz = sin(theta) * sin(phi)
                val index = vertex(x + radius * nx, y + radius * ny, z + radius * nz, nx, ny, nz, HALF, HALF)
                if (ring == 0 && segment == 0) first = index
            }
        }
        val rowSize = PIN_SPHERE_SEGMENTS + 1
        for (ring in 0 until PIN_SPHERE_RINGS) {
            for (segment in 0 until PIN_SPHERE_SEGMENTS) {
                val a = first + ring * rowSize + segment
                val b = a + rowSize
                val c = b + 1
                val d = a + 1
                triangle(a, d, c)
                triangle(a, c, b)
            }
        }
    }

    /** A line through [points], [width] wide and closed back to the first when [closed], with its corners covered. */
    fun polyline(points: List<Vec2>, closed: Boolean, width: Double, y: Double): MeshData {
        val count = if (closed) points.size else (points.size - 1).coerceAtLeast(0)
        val writer = MeshWriter(count * QUAD_VERTICES, count * QUAD_TRIANGLES)
        for (i in 0 until count) {
            val a = points[i]
            val b = points[(i + 1) % points.size]
            val length = a.distanceTo(b)
            if (length == 0.0) continue
            val along = (b - a) * (width / 2 / length)
            writer.quadAlong(a.x - along.x, a.z - along.z, b.x + along.x, b.z + along.z, width, y)
        }
        return writer.build()
    }

    /** Footprint outlines in one mesh (SP-04's warning outlines). */
    fun outlines(footprints: List<Obb>, width: Double, y: Double): MeshData {
        val writer = MeshWriter(footprints.size * OUTLINE_SIDES * QUAD_VERTICES, footprints.size * OUTLINE_SIDES * QUAD_TRIANGLES)
        for (footprint in footprints) {
            val corners = footprint.corners()
            for (i in corners.indices) {
                val a = corners[i]
                val b = corners[(i + 1) % corners.size]
                val along = (b - a) * (width / 2 / (b - a).length())
                writer.quadAlong(a.x - along.x, a.z - along.z, b.x + along.x, b.z + along.z, width, y)
            }
        }
        return writer.build()
    }

    /** Dashed lines in one mesh (SP-05's clearance lines). A line of no length draws nothing. */
    fun dashes(lines: List<Pair<Vec2, Vec2>>, width: Double, dash: Double, gap: Double, y: Double): MeshData {
        val period = dash + gap
        val quads = lines.sumOf { (a, b) -> ceil(a.distanceTo(b) / period).toInt() + 1 }
        val writer = MeshWriter(quads * QUAD_VERTICES, quads * QUAD_TRIANGLES)
        for ((a, b) in lines) writer.dashesAlong(a.x, a.z, b.x, b.z, width, dash, gap, y)
        return writer.build()
    }

    /** Measuring tapes (SP-05): the strip, ticks across it every `TICK_M`, a disc at each end, and one for a tape still waiting for its B. */
    fun tapes(tapes: List<Measurement>, pending: Vec2?): MeshData {
        val discs = tapes.size * 2 + if (pending != null) 1 else 0
        val ticks = tapes.sumOf { floor(it.length / MeasureConfig.TICK_M).toInt() }
        val writer =
            MeshWriter(
                (tapes.size + ticks) * QUAD_VERTICES + discs * (TAPE_DISC_SEGMENTS + 1),
                (tapes.size + ticks) * QUAD_TRIANGLES + discs * TAPE_DISC_SEGMENTS,
            )
        val y = OverlayConfig.TAPE_LIFT_M
        for (tape in tapes) {
            val length = tape.length
            if (length > 0.0) {
                writer.quadAlong(tape.a.x, tape.a.z, tape.b.x, tape.b.z, OverlayConfig.TAPE_WIDTH_M, y)
                val along = (tape.b - tape.a) * (1 / length)
                var mark = MeasureConfig.TICK_M
                while (mark < length) {
                    val at = tape.a + along * mark
                    val half = along * (OverlayConfig.TAPE_TICK_D_M / 2)
                    writer.quadAlong(at.x - half.x, at.z - half.z, at.x + half.x, at.z + half.z, OverlayConfig.TAPE_TICK_W_M, y)
                    mark += MeasureConfig.TICK_M
                }
            }
            writer.discAt(tape.a, OverlayConfig.TAPE_END_DISC_M, TAPE_DISC_SEGMENTS, y)
            writer.discAt(tape.b, OverlayConfig.TAPE_END_DISC_M, TAPE_DISC_SEGMENTS, y)
        }
        pending?.let { writer.discAt(it, OverlayConfig.TAPE_END_DISC_M, TAPE_DISC_SEGMENTS, y) }
        return writer.build()
    }

    /** Pins at [points] (SP-05): a pole with a sphere on top, in one mesh per kind. */
    fun pins(points: List<Vec2>): MeshData =
        pins(points, OverlayConfig.PIN_POLE_W_M, OverlayConfig.PIN_POLE_H_M, OverlayConfig.PIN_SPHERE_M)

    /** The same at other sizes: the preview's pins are thicker (UI-11). */
    fun pins(points: List<Vec2>, poleWidth: Double, poleHeight: Double, sphereRadius: Double): MeshData {
        val sphereVertices = (PIN_SPHERE_SEGMENTS + 1) * (PIN_SPHERE_RINGS + 1)
        val sphereTriangles = 2 * PIN_SPHERE_SEGMENTS * PIN_SPHERE_RINGS
        val writer =
            MeshWriter(
                points.size * (BoxMeshBuilder.VERTICES + sphereVertices),
                points.size * (BoxMeshBuilder.TRIANGLES + sphereTriangles),
            )
        for (p in points) {
            writer.box(OrientedBox(poleWidth, poleHeight, poleWidth, p.x, poleHeight / 2, p.z))
            writer.sphereAt(p.x, poleHeight, p.z, sphereRadius)
        }
        return writer.build()
    }

    /** One flat disc facing up. */
    fun disc(at: Vec2, radius: Double, segments: Int, y: Double): MeshData {
        val writer = MeshWriter(segments + 1, segments)
        writer.discAt(at, radius, segments, y)
        return writer.build()
    }

    /** One quad from (ax, az) to (bx, bz), [width] wide, facing up. */
    private fun MeshWriter.quadAlong(ax: Double, az: Double, bx: Double, bz: Double, width: Double, y: Double) {
        val length = hypot(bx - ax, bz - az)
        if (length == 0.0) return
        // (sideX, sideZ) is the direction to the left of A → B seen from above.
        val sideX = (bz - az) / length * width / 2
        val sideZ = -(bx - ax) / length * width / 2
        val a = vertex(ax + sideX, y, az + sideZ, 0.0, 1.0, 0.0, 0.0, 0.0)
        val b = vertex(ax - sideX, y, az - sideZ, 0.0, 1.0, 0.0, 0.0, 1.0)
        val c = vertex(bx - sideX, y, bz - sideZ, 0.0, 1.0, 0.0, 1.0, 1.0)
        val d = vertex(bx + sideX, y, bz + sideZ, 0.0, 1.0, 0.0, 1.0, 0.0)
        triangle(a, b, c)
        triangle(a, c, d)
    }

    private const val TAPE_DISC_SEGMENTS = 12
    private const val PIN_SPHERE_SEGMENTS = 8
    private const val PIN_SPHERE_RINGS = 6
    private const val MIN_POLYGON = 3
    private const val QUAD_VERTICES = 4
    private const val OUTLINE_SIDES = 4
    private const val QUAD_TRIANGLES = 2
    private const val LINE_ROUNDING = 1e-6
    private const val END_EPSILON = 1e-9
    private const val HALF = 0.5
}
