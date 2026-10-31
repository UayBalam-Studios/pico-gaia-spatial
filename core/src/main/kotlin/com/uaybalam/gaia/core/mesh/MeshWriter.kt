package com.uaybalam.gaia.core.mesh

/** Collects vertices and triangles into [MeshData] for the mesh builders. */
internal class MeshWriter(vertexCapacity: Int, triangleCapacity: Int) {
    private val positions = FloatArray(vertexCapacity * 3)
    private val normals = FloatArray(vertexCapacity * 3)
    private val uvs = FloatArray(vertexCapacity * 2)
    private val indices = IntArray(triangleCapacity * 3)
    private var vertexCount = 0
    private var indexCount = 0

    /** Adds a vertex and returns its index. */
    fun vertex(x: Double, y: Double, z: Double, nx: Double, ny: Double, nz: Double, u: Double, v: Double): Int {
        val p = vertexCount * 3
        positions[p] = x.toFloat()
        positions[p + 1] = y.toFloat()
        positions[p + 2] = z.toFloat()
        normals[p] = nx.toFloat()
        normals[p + 1] = ny.toFloat()
        normals[p + 2] = nz.toFloat()
        val t = vertexCount * 2
        uvs[t] = u.toFloat()
        uvs[t + 1] = v.toFloat()
        return vertexCount++
    }

    fun triangle(a: Int, b: Int, c: Int) {
        indices[indexCount++] = a
        indices[indexCount++] = b
        indices[indexCount++] = c
    }

    fun build(): MeshData =
        MeshData(
            positions.copyOf(vertexCount * 3),
            normals.copyOf(vertexCount * 3),
            uvs.copyOf(vertexCount * 2),
            indices.copyOf(indexCount),
        )
}
