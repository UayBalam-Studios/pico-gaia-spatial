package com.uaybalam.gaia.core.mesh

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GmeshCodecTest {
    private val models = File(System.getProperty("assetsDir"), "models")
    private val meta by lazy { GmeshCodec.parseMeta(File(models, "meta.json").readText())!! }

    /** Two triangles in two submeshes: the second is glass. */
    private val positions = floatArrayOf(0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f, 0f, 2f, 0f, 0f, 3f, 0f, 0f, 2f, 1f, 0f)
    private val normals = FloatArray(18) { if (it % 3 == 2) 1f else 0f }
    private val uvs = FloatArray(12) { it / 12f }
    private val indices = intArrayOf(0, 1, 2, 3, 4, 5)

    private fun bytes(magic: String = "GMSH", version: Int = 1, wide: Boolean = false): ByteArray {
        val buffer = ByteBuffer.allocate(1024).order(ByteOrder.LITTLE_ENDIAN)
        buffer.put(magic.toByteArray())
        buffer.putShort(version.toShort())
        buffer.putShort((if (wide) 1 else 0).toShort())
        buffer.putInt(positions.size / 3)
        buffer.putInt(indices.size)
        buffer.putShort(2)
        buffer.put(GmeshCodec.SLOT_OPAQUE.toByte()).putInt(0).putInt(3)
        buffer.put(GmeshCodec.SLOT_GLASS.toByte()).putInt(3).putInt(3)
        positions.forEach(buffer::putFloat)
        normals.forEach(buffer::putFloat)
        uvs.forEach(buffer::putFloat)
        indices.forEach { if (wide) buffer.putInt(it) else buffer.putShort(it.toShort()) }
        floatArrayOf(0f, 0f, 0f, 3f, 1f, 0f).forEach(buffer::putFloat)
        return buffer.array().copyOf(buffer.position())
    }

    @Test
    fun `a two-submesh mesh round-trips exactly`() {
        for (wide in listOf(false, true)) {
            val model = GmeshCodec.parse(bytes(wide = wide))!!
            assertArrayEquals(positions, model.mesh.positions, 0f)
            assertArrayEquals(normals, model.mesh.normals, 0f)
            assertArrayEquals(uvs, model.mesh.uvs, 0f)
            assertArrayEquals(indices, model.mesh.indices)
            assertEquals(2, model.mesh.submeshes.size)
            assertEquals(GmeshCodec.SLOT_GLASS, model.mesh.submeshes[1].materialSlot)
            assertEquals(3, model.mesh.submeshes[1].firstIndex)
            assertEquals(3.0, model.max.x, 0.0)
        }
    }

    @Test
    fun `each material becomes a mesh of its own`() {
        val mesh = GmeshCodec.parse(bytes())!!.mesh
        val glass = mesh.part(GmeshCodec.SLOT_GLASS)!!
        assertEquals(3, glass.vertexCount)
        assertArrayEquals(intArrayOf(0, 1, 2), glass.indices)
        assertEquals(2f, glass.positions[0], 0f)
        assertEquals(mesh.uvs[6], glass.uvs[0], 0f)
        assertEquals(3, mesh.part(GmeshCodec.SLOT_OPAQUE)!!.vertexCount)
        val plain = MeshData(positions, normals, uvs, indices)
        assertEquals(plain, plain.part(GmeshCodec.SLOT_OPAQUE))
        assertNull(plain.part(GmeshCodec.SLOT_GLASS))
    }

    @Test
    fun `bad magic and version 2 are refused`() {
        assertNull(GmeshCodec.parse(bytes(magic = "NOPE")))
        assertNull(GmeshCodec.parse(bytes(version = 2)))
    }

    @Test
    fun `a truncated file is refused`() {
        val whole = bytes()
        assertNull(GmeshCodec.parse(whole.copyOf(whole.size - 4)))
        assertNull(GmeshCodec.parse(ByteArray(0)))
    }

    @Test
    fun `the real assets parse and agree with meta_json`() {
        assertEquals(20, meta.size)
        for ((id, entry) in meta) {
            val model = GmeshCodec.parse(File(models, "$id.gmesh").readBytes()) ?: error("$id didn't parse")
            assertTrue("$id: ${entry.triangles} triangles", entry.triangles <= 3000)
            assertEquals(id, entry.triangles, model.mesh.triangleCount)
            assertEquals(id, entry.min.x, model.min.x, BOUNDS_EPS)
            assertEquals(id, entry.min.y, model.min.y, BOUNDS_EPS)
            assertEquals(id, entry.min.z, model.min.z, BOUNDS_EPS)
            assertEquals(id, entry.max.x, model.max.x, BOUNDS_EPS)
            assertEquals(id, entry.max.y, model.max.y, BOUNDS_EPS)
            assertEquals(id, entry.max.z, model.max.z, BOUNDS_EPS)
            val hasGlass = model.mesh.submeshes.any { it.materialSlot == GmeshCodec.SLOT_GLASS }
            assertEquals(id, id == "greenhouse" || id == "shed", hasGlass)
            assertTrue("$id: ${entry.hull.size} hull points", entry.hull.size in 4..64)
        }
    }

    private companion object {
        const val BOUNDS_EPS = 1e-5
    }
}
