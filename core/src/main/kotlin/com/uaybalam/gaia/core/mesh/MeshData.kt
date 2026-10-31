package com.uaybalam.gaia.core.mesh

/** A run of triangle indices drawn with one material slot (TECH-04). */
class Submesh(val firstIndex: Int, val indexCount: Int, val materialSlot: Int)

/**
 * Mesh buffers built in `:core` (TECH-04, TECH-07): xyz [positions] and [normals], uv pairs in [uvs] with a top-left
 * origin, and triangle [indices], counterclockwise seen from the front. `:app` converts them into the SDK's MeshModel.
 * With no [submeshes], the whole mesh uses material slot 0.
 */
class MeshData(
    val positions: FloatArray,
    val normals: FloatArray,
    val uvs: FloatArray,
    val indices: IntArray,
    val submeshes: List<Submesh> = emptyList(),
) {
    val vertexCount: Int get() = positions.size / COMPONENTS
    val triangleCount: Int get() = indices.size / COMPONENTS

    private companion object {
        const val COMPONENTS = 3
    }
}
