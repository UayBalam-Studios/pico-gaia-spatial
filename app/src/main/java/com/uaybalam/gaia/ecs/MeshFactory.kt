package com.uaybalam.gaia.ecs

import com.pico.spatial.core.ecs.resource.MeshModel
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.math.Vector2
import com.pico.spatial.core.math.Vector3
import com.uaybalam.gaia.config.PlatformConfig
import com.uaybalam.gaia.core.mesh.MeshData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Turns `:core` [MeshData] into SDK meshes (TECH-07). */
object MeshFactory {
    /** The SDK's MeshModel for [mesh]. Plain data, so it can be built off the main thread. */
    fun model(mesh: MeshData): MeshModel {
        val count = mesh.vertexCount
        val positions = ArrayList<Vector3>(count)
        val normals = ArrayList<Vector3>(count)
        val uvs = ArrayList<Vector2>(count)
        for (i in 0 until count) {
            positions += Vector3(mesh.positions[i * 3], mesh.positions[i * 3 + 1], mesh.positions[i * 3 + 2])
            normals += Vector3(mesh.normals[i * 3], mesh.normals[i * 3 + 1], mesh.normals[i * 3 + 2])
            val v = mesh.uvs[i * 2 + 1]
            uvs += Vector2(mesh.uvs[i * 2], if (PlatformConfig.FLIP_V) 1f - v else v)
        }
        return MeshModel(positions = positions, triangleIndices = mesh.indices.asList(), normals = normals, uv0 = uvs)
    }

    /** The renderable mesh. */
    fun resource(model: MeshModel, name: String): MeshResource =
        MeshResource.createWithMeshModel(model = model, bounds = null, name = name)

    /**
     * Runs [block] (mesh and texture creation) on Dispatchers.Default, or on the calling thread when the SDK refuses it
     * there. GlobeHop measured both on the same SDK; Phase 1's `probe_mesh_thread` measures it here (TECH-07).
     */
    suspend fun <T> offMain(block: () -> T): T =
        withContext(Dispatchers.Default) { runCatching(block) }.getOrElse { block() }
}
