package com.uaybalam.gaia.core.mesh

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BoxMeshBuilderTest {
    private val box = BoxMeshBuilder.build(2.0, 3.0, 4.0)

    @Test
    fun itHasFlatFaces() {
        assertEquals(24, box.vertexCount)
        assertEquals(12, box.triangleCount)
    }

    @Test
    fun itsBoundsEqualTheRequestedSize() {
        assertEquals(2.0, extent(box.positions, 0), DELTA)
        assertEquals(3.0, extent(box.positions, 1), DELTA)
        assertEquals(4.0, extent(box.positions, 2), DELTA)
    }

    @Test
    fun theCenterMovesIt() {
        val moved = BoxMeshBuilder.build(1.0, 1.0, 1.0, centerY = 0.5)
        val ys = (0 until moved.vertexCount).map { moved.positions[it * 3 + 1] }
        assertEquals(0f, ys.min(), DELTA.toFloat())
        assertEquals(1f, ys.max(), DELTA.toFloat())
    }

    @Test
    fun normalsPointOutward() {
        for (v in 0 until box.vertexCount) {
            val dot =
                box.positions[v * 3] * box.normals[v * 3] +
                    box.positions[v * 3 + 1] * box.normals[v * 3 + 1] +
                    box.positions[v * 3 + 2] * box.normals[v * 3 + 2]
            assertTrue("vertex $v", dot > 0)
        }
    }

    @Test
    fun trianglesWindCounterclockwiseSeenFromOutside() {
        for (t in 0 until box.triangleCount) {
            val i0 = box.indices[t * 3]
            val n = faceNormal(box, t)
            val dot = n[0] * box.normals[i0 * 3] + n[1] * box.normals[i0 * 3 + 1] + n[2] * box.normals[i0 * 3 + 2]
            assertTrue("triangle $t", dot > 0)
        }
    }

    @Test
    fun faceUvPutsOnePointOnEachFace() {
        val swatch = BoxMeshBuilder.build(1.0, 1.0, 1.0) { face -> face.ordinal * 0.1 to 0.5 }
        for (v in 0 until 4) assertEquals(0f, swatch.uvs[v * 2], DELTA.toFloat())
        for (v in 4 until 8) assertEquals(0.1f, swatch.uvs[v * 2], DELTA.toFloat())
    }

    private fun extent(positions: FloatArray, axis: Int): Double {
        val values = positions.filterIndexed { index, _ -> index % 3 == axis }
        return (values.max() - values.min()).toDouble()
    }

    private fun faceNormal(mesh: MeshData, triangle: Int): DoubleArray {
        fun p(index: Int, axis: Int) = mesh.positions[mesh.indices[triangle * 3 + index] * 3 + axis].toDouble()
        val ux = p(1, 0) - p(0, 0)
        val uy = p(1, 1) - p(0, 1)
        val uz = p(1, 2) - p(0, 2)
        val vx = p(2, 0) - p(0, 0)
        val vy = p(2, 1) - p(0, 1)
        val vz = p(2, 2) - p(0, 2)
        return doubleArrayOf(uy * vz - uz * vy, uz * vx - ux * vz, ux * vy - uy * vx)
    }

    private companion object {
        const val DELTA = 1e-6
    }
}
