package com.uaybalam.gaia.core.mesh

import org.junit.Assert.assertEquals
import org.junit.Test

class LabelQuadBuilderTest {
    private val cell = AtlasCell(0.1f, 0.2f, 0.3f, 0.4f)

    @Test
    fun `a label facing plus Z has plus X on the viewer's right`() {
        val mesh = LabelQuadBuilder.build(listOf(LabelQuad(1.0, 2.0, 3.0, 0.0, 1.0, 1.0, 0.5, cell)))
        assertEquals(2, mesh.triangleCount)
        // The first vertex is the top-left corner, seen from the front.
        assertEquals(0.5f, mesh.positions[0], DELTA)
        assertEquals(2.25f, mesh.positions[1], DELTA)
        assertEquals(3f, mesh.positions[2], DELTA)
        assertEquals(0.1f, mesh.uvs[0], DELTA)
        assertEquals(0.2f, mesh.uvs[1], DELTA)
        // The third is the bottom-right.
        assertEquals(1.5f, mesh.positions[6], DELTA)
        assertEquals(1.75f, mesh.positions[7], DELTA)
        assertEquals(0.3f, mesh.uvs[4], DELTA)
        assertEquals(0.4f, mesh.uvs[5], DELTA)
        assertEquals(1f, mesh.normals[2], DELTA)
    }

    @Test
    fun `a label facing plus X has minus Z on the viewer's right`() {
        val mesh = LabelQuadBuilder.build(listOf(LabelQuad(0.0, 0.0, 0.0, 1.0, 0.0, 2.0, 1.0, cell)))
        assertEquals(1f, mesh.positions[2], DELTA)
        assertEquals(-1f, mesh.positions[8], DELTA)
    }

    @Test
    fun `labels share one mesh`() {
        val mesh = LabelQuadBuilder.build(List(3) { LabelQuad(it.toDouble(), 0.0, 0.0, 0.0, 1.0, 1.0, 1.0, cell) })
        assertEquals(6, mesh.triangleCount)
        assertEquals(12, mesh.vertexCount)
    }

    private companion object {
        const val DELTA = 1e-5f
    }
}
