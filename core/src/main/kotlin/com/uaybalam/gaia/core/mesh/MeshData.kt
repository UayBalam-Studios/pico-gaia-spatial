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

    /**
     * The triangles of material [slot] as a mesh of their own, or null if it has none. The SDK's MeshModel holds one triangle
     * list, so each material becomes its own mesh.
     */
    fun part(slot: Int): MeshData? {
        if (submeshes.isEmpty()) return if (slot == 0) this else null
        val runs = submeshes.filter { it.materialSlot == slot }
        if (runs.isEmpty()) return null
        val newIndex = IntArray(vertexCount) { UNUSED }
        var used = 0
        val kept = IntArray(runs.sumOf { it.indexCount })
        var at = 0
        for (run in runs) {
            for (i in run.firstIndex until run.firstIndex + run.indexCount) {
                val old = indices[i]
                if (newIndex[old] == UNUSED) newIndex[old] = used++
                kept[at++] = newIndex[old]
            }
        }
        val keptPositions = FloatArray(used * COMPONENTS)
        val keptNormals = FloatArray(used * COMPONENTS)
        val keptUvs = FloatArray(used * UV_COMPONENTS)
        for (old in 0 until vertexCount) {
            val new = newIndex[old]
            if (new == UNUSED) continue
            positions.copyInto(keptPositions, new * COMPONENTS, old * COMPONENTS, (old + 1) * COMPONENTS)
            normals.copyInto(keptNormals, new * COMPONENTS, old * COMPONENTS, (old + 1) * COMPONENTS)
            uvs.copyInto(keptUvs, new * UV_COMPONENTS, old * UV_COMPONENTS, (old + 1) * UV_COMPONENTS)
        }
        return MeshData(keptPositions, keptNormals, keptUvs, kept)
    }

    private companion object {
        const val COMPONENTS = 3
        const val UV_COMPONENTS = 2
        const val UNUSED = -1
    }
}
