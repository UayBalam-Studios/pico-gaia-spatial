package com.uaybalam.gaia.core.mesh

/** A label's cell in the atlas, as UVs with a top-left origin. */
data class AtlasCell(val u0: Float, val v0: Float, val u1: Float, val v1: Float)

/**
 * One label as a quad: its center, the horizontal unit vector ([facingX], [facingZ]) toward the viewer (yaw-only facing,
 * SP-05), its size in meters and its atlas cell.
 */
class LabelQuad(
    val x: Double,
    val y: Double,
    val z: Double,
    val facingX: Double,
    val facingZ: Double,
    val widthM: Double,
    val heightM: Double,
    val cell: AtlasCell,
)

/** Every label as one mesh (SP-05, §6.2): 4 vertices and 2 triangles each, counterclockwise from the front. */
object LabelQuadBuilder {
    fun build(quads: List<LabelQuad>): MeshData {
        val writer = MeshWriter(quads.size * CORNERS, quads.size * TRIANGLES)
        for (quad in quads) {
            // The viewer's right is up × facing.
            val rightX = quad.facingZ
            val rightZ = -quad.facingX
            val w = quad.widthM / 2
            val h = quad.heightM / 2
            val cell = quad.cell
            val first =
                writer.vertex(quad.x - rightX * w, quad.y + h, quad.z - rightZ * w, quad.facingX, 0.0, quad.facingZ, cell.u0.toDouble(), cell.v0.toDouble())
            writer.vertex(quad.x - rightX * w, quad.y - h, quad.z - rightZ * w, quad.facingX, 0.0, quad.facingZ, cell.u0.toDouble(), cell.v1.toDouble())
            writer.vertex(quad.x + rightX * w, quad.y - h, quad.z + rightZ * w, quad.facingX, 0.0, quad.facingZ, cell.u1.toDouble(), cell.v1.toDouble())
            writer.vertex(quad.x + rightX * w, quad.y + h, quad.z + rightZ * w, quad.facingX, 0.0, quad.facingZ, cell.u1.toDouble(), cell.v0.toDouble())
            writer.triangle(first, first + 1, first + 2)
            writer.triangle(first, first + 2, first + 3)
        }
        return writer.build()
    }

    private const val CORNERS = 4
    private const val TRIANGLES = 2
}
