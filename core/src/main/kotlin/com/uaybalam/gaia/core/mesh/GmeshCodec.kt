package com.uaybalam.gaia.core.mesh

import com.uaybalam.gaia.core.geom.Vec3
import java.nio.BufferUnderflowException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** One model's mesh and its bounds in meters, as `tools/gen_models.py` wrote them (DATA-02). */
class ModelMesh(val mesh: MeshData, val min: Vec3, val max: Vec3)

/** One model's entry in `meta.json` (DATA-02): [hull] holds the points its sun shadow is projected from (FR-28). */
class ModelMeta(val triangles: Int, val min: Vec3, val max: Vec3, val heightM: Double, val submeshes: Int, val hull: List<Vec3>)

/** Reads `.gmesh` files and `meta.json` (DATA-02, FR-29). Anything else gives null, which falls back to the PH box. */
object GmeshCodec {
    const val SLOT_OPAQUE = 0
    const val SLOT_GLASS = 1

    private val json = Json { ignoreUnknownKeys = true }

    fun parse(bytes: ByteArray): ModelMesh? =
        try {
            read(ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN))
        } catch (_: BufferUnderflowException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }

    private fun read(buffer: ByteBuffer): ModelMesh? {
        val magic = ByteArray(MAGIC.size).also(buffer::get)
        if (!magic.contentEquals(MAGIC)) return null
        if (buffer.short.toInt() != VERSION) return null
        val wide = buffer.short.toInt() and FLAG_32_BIT != 0
        val vertexCount = buffer.int
        val indexCount = buffer.int
        val submeshCount = buffer.short.toInt()
        if (vertexCount < 0 || indexCount < 0 || submeshCount < 0) return null
        val submeshes = List(submeshCount) { readSubmesh(buffer, indexCount) ?: return null }
        val positions = FloatArray(vertexCount * XYZ).also { buffer.asFloatBuffer().get(it) }
        buffer.skipFloats(positions.size)
        val normals = FloatArray(vertexCount * XYZ).also { buffer.asFloatBuffer().get(it) }
        buffer.skipFloats(normals.size)
        val uvs = FloatArray(vertexCount * UV).also { buffer.asFloatBuffer().get(it) }
        buffer.skipFloats(uvs.size)
        val indices = IntArray(indexCount) { if (wide) buffer.int else buffer.short.toInt() and U16 }
        if (indices.any { it !in 0 until vertexCount }) return null
        val min = Vec3(buffer.float.toDouble(), buffer.float.toDouble(), buffer.float.toDouble())
        val max = Vec3(buffer.float.toDouble(), buffer.float.toDouble(), buffer.float.toDouble())
        if (buffer.hasRemaining()) return null
        return ModelMesh(MeshData(positions, normals, uvs, indices, submeshes), min, max)
    }

    private fun readSubmesh(buffer: ByteBuffer, indexCount: Int): Submesh? {
        val material = buffer.get().toInt()
        val first = buffer.int
        val count = buffer.int
        if (material != SLOT_OPAQUE && material != SLOT_GLASS) return null
        if (first < 0 || count < 0 || first + count > indexCount) return null
        return Submesh(first, count, material)
    }

    private fun ByteBuffer.skipFloats(count: Int) {
        position(position() + count * Float.SIZE_BYTES)
    }

    /** The models by type id, or null if the file can't be read. */
    fun parseMeta(text: String): Map<String, ModelMeta>? =
        try {
            val file = json.decodeFromString<MetaFile>(text)
            if (file.schema == META_SCHEMA && file.version == META_VERSION) file.models.mapValues { it.value.toMeta() } else null
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }

    private fun List<Double>.toVec3(): Vec3 {
        require(size == XYZ) { "expected $XYZ numbers, got $size" }
        return Vec3(this[0], this[1], this[2])
    }

    @Serializable
    private class MetaFile(val schema: String, val version: Int, val models: Map<String, ModelDto>)

    @Serializable
    private class ModelDto(
        val triangles: Int,
        val min: List<Double>,
        val max: List<Double>,
        val height: Double,
        val submeshes: Int,
        val hull: List<List<Double>>,
    ) {
        fun toMeta() = ModelMeta(triangles, min.toVec3(), max.toVec3(), height, submeshes, hull.map { it.toVec3() })
    }

    private val MAGIC = byteArrayOf('G'.code.toByte(), 'M'.code.toByte(), 'S'.code.toByte(), 'H'.code.toByte())
    private const val VERSION = 1
    private const val FLAG_32_BIT = 1
    private const val XYZ = 3
    private const val UV = 2
    private const val U16 = 0xFFFF
    private const val META_SCHEMA = "gaia.models"
    private const val META_VERSION = 1
}
