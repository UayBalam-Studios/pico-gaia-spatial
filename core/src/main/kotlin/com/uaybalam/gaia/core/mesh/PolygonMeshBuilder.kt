package com.uaybalam.gaia.core.mesh

import com.uaybalam.gaia.core.geom.PolygonOps
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.geom.Vec3

/**
 * A ground polygon extruded from [y0] to [y1] (the preview's soil, UI-11): the top and the bottom are triangulated
 * (n − 2 triangles each) and each side is its own quad, so every face is flat with an outward normal.
 */
object PolygonMeshBuilder {
    fun prism(vertices: List<Vec2>, y0: Double, y1: Double): MeshData {
        val ring = PolygonOps.normalize(vertices)
        val n = ring.size
        val caps = PolygonOps.triangulate(ring)
        val writer = MeshWriter(2 * n + SIDE_VERTICES * n, caps.size / CORNERS * 2 + SIDE_TRIANGLES * n)
        cap(writer, ring, caps, y1, Vec3.UP)
        cap(writer, ring, caps, y0, Vec3(0.0, -1.0, 0.0))
        for (i in 0 until n) {
            val a = ring[i]
            val b = ring[(i + 1) % n]
            val along = b - a
            val length = along.length()
            if (length == 0.0) continue
            // With the ring's signed area positive, (dz, −dx) points out of the polygon, concave corners included.
            val normal = Vec3(along.z / length, 0.0, -along.x / length)
            val p0 = writer.vertex(a.x, y0, a.z, normal.x, normal.y, normal.z, 0.0, 0.0)
            val p1 = writer.vertex(b.x, y0, b.z, normal.x, normal.y, normal.z, 1.0, 0.0)
            val p2 = writer.vertex(b.x, y1, b.z, normal.x, normal.y, normal.z, 1.0, 1.0)
            val p3 = writer.vertex(a.x, y1, a.z, normal.x, normal.y, normal.z, 0.0, 1.0)
            facing(writer, Vec3(a.x, y0, a.z), Vec3(b.x, y0, b.z), Vec3(b.x, y1, b.z), normal, p0, p1, p2)
            facing(writer, Vec3(a.x, y0, a.z), Vec3(b.x, y1, b.z), Vec3(a.x, y1, a.z), normal, p0, p2, p3)
        }
        return writer.build()
    }

    private fun cap(writer: MeshWriter, ring: List<Vec2>, triangles: IntArray, y: Double, normal: Vec3) {
        val first = ring.map { writer.vertex(it.x, y, it.z, normal.x, normal.y, normal.z, HALF, HALF) }
        for (t in triangles.indices step CORNERS) {
            val a = ring[triangles[t]]
            val b = ring[triangles[t + 1]]
            val c = ring[triangles[t + 2]]
            facing(writer, Vec3(a.x, y, a.z), Vec3(b.x, y, b.z), Vec3(c.x, y, c.z), normal, first[triangles[t]], first[triangles[t + 1]], first[triangles[t + 2]])
        }
    }

    /** Writes the triangle so it runs counterclockwise seen from [normal]'s side, like the other builders' faces. */
    private fun facing(writer: MeshWriter, a: Vec3, b: Vec3, c: Vec3, normal: Vec3, ia: Int, ib: Int, ic: Int) {
        if (((b - a) cross (c - a)) dot normal >= 0) writer.triangle(ia, ib, ic) else writer.triangle(ia, ic, ib)
    }

    private const val CORNERS = 3
    private const val SIDE_VERTICES = 4
    private const val SIDE_TRIANGLES = 2
    private const val HALF = 0.5
}
