package com.uaybalam.gaia.core.mesh

import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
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
        if (length > 0.0) {
            val ux = (bx - ax) / length
            val uz = (bz - az) / length
            var start = 0.0
            while (start < length - END_EPSILON) {
                val end = minOf(start + dash, length)
                writer.quadAlong(ax + ux * start, az + uz * start, ax + ux * end, az + uz * end, width, y)
                start += period
            }
        }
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

    private const val QUAD_VERTICES = 4
    private const val QUAD_TRIANGLES = 2
    private const val LINE_ROUNDING = 1e-6
    private const val END_EPSILON = 1e-9
    private const val HALF = 0.5
}
