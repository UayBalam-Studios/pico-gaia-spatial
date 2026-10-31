package com.uaybalam.gaia.core.mesh

/** Boxes with flat faces (§6.2): 24 vertices, 12 triangles, outward normals. */
object BoxMeshBuilder {
    /** The six faces in the order [build]'s face UVs use. */
    enum class Face { RIGHT, LEFT, TOP, BOTTOM, FRONT, BACK }

    /**
     * A [sizeX] × [sizeY] × [sizeZ] box centered on ([centerX], [centerY], [centerZ]). Each face maps the whole texture
     * unless [faceUv] gives it one point, for palette swatches: `faceUv(face)` returns its (u, v) with a top-left origin.
     */
    fun build(
        sizeX: Double,
        sizeY: Double,
        sizeZ: Double,
        centerX: Double = 0.0,
        centerY: Double = 0.0,
        centerZ: Double = 0.0,
        faceUv: ((Face) -> Pair<Double, Double>)? = null,
    ): MeshData {
        val writer = MeshWriter(VERTICES, TRIANGLES)
        val hx = sizeX / 2
        val hy = sizeY / 2
        val hz = sizeZ / 2
        for (face in Face.entries) {
            val spec = FACES.getValue(face)
            val uv = faceUv?.invoke(face)
            val first = writer.run {
                var firstIndex = 0
                for (corner in spec.corners.indices) {
                    val c = spec.corners[corner]
                    val u = uv?.first ?: CORNER_UV[corner * 2]
                    val v = uv?.second ?: CORNER_UV[corner * 2 + 1]
                    val index =
                        vertex(
                            centerX + c[0] * hx,
                            centerY + c[1] * hy,
                            centerZ + c[2] * hz,
                            spec.normal[0],
                            spec.normal[1],
                            spec.normal[2],
                            u,
                            v,
                        )
                    if (corner == 0) firstIndex = index
                }
                firstIndex
            }
            writer.triangle(first, first + 1, first + 2)
            writer.triangle(first, first + 2, first + 3)
        }
        return writer.build()
    }

    private class FaceSpec(val normal: DoubleArray, val corners: List<DoubleArray>)

    private fun corner(x: Int, y: Int, z: Int) = doubleArrayOf(x.toDouble(), y.toDouble(), z.toDouble())

    private fun normal(x: Int, y: Int, z: Int) = doubleArrayOf(x.toDouble(), y.toDouble(), z.toDouble())

    // Corners run counterclockwise seen from outside: top-left, bottom-left, bottom-right, top-right.
    private val FACES =
        mapOf(
            Face.RIGHT to FaceSpec(normal(1, 0, 0), listOf(corner(1, 1, 1), corner(1, -1, 1), corner(1, -1, -1), corner(1, 1, -1))),
            Face.LEFT to FaceSpec(normal(-1, 0, 0), listOf(corner(-1, 1, -1), corner(-1, -1, -1), corner(-1, -1, 1), corner(-1, 1, 1))),
            Face.TOP to FaceSpec(normal(0, 1, 0), listOf(corner(-1, 1, -1), corner(-1, 1, 1), corner(1, 1, 1), corner(1, 1, -1))),
            Face.BOTTOM to FaceSpec(normal(0, -1, 0), listOf(corner(-1, -1, 1), corner(-1, -1, -1), corner(1, -1, -1), corner(1, -1, 1))),
            Face.FRONT to FaceSpec(normal(0, 0, 1), listOf(corner(-1, 1, 1), corner(-1, -1, 1), corner(1, -1, 1), corner(1, 1, 1))),
            Face.BACK to FaceSpec(normal(0, 0, -1), listOf(corner(1, 1, -1), corner(1, -1, -1), corner(-1, -1, -1), corner(-1, 1, -1))),
        )

    private val CORNER_UV = doubleArrayOf(0.0, 0.0, 0.0, 1.0, 1.0, 1.0, 1.0, 0.0)
    private const val VERTICES = 24
    private const val TRIANGLES = 12
}
