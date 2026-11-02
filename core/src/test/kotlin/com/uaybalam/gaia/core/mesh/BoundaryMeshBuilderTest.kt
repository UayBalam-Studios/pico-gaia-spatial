package com.uaybalam.gaia.core.mesh

import com.uaybalam.gaia.core.config.OverlayConfig
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.plan.Measurement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BoundaryMeshBuilderTest {
    private val square = listOf(Vec2(-5.0, -5.0), Vec2(5.0, -5.0), Vec2(5.0, 5.0), Vec2(-5.0, 5.0))

    private fun heights(mesh: MeshData) = (1 until mesh.positions.size step 3).map { mesh.positions[it].toDouble() }

    /** Every triangle's normal points away from [center]. */
    private fun assertOutward(mesh: MeshData, cx: Double, cy: Double, cz: Double) {
        for (t in mesh.indices.indices step 3) {
            val p = { i: Int -> doubleArrayOf(mesh.positions[i * 3].toDouble(), mesh.positions[i * 3 + 1].toDouble(), mesh.positions[i * 3 + 2].toDouble()) }
            val a = p(mesh.indices[t])
            val b = p(mesh.indices[t + 1])
            val c = p(mesh.indices[t + 2])
            val ux = b[0] - a[0]
            val uy = b[1] - a[1]
            val uz = b[2] - a[2]
            val vx = c[0] - a[0]
            val vy = c[1] - a[1]
            val vz = c[2] - a[2]
            val nx = uy * vz - uz * vy
            val ny = uz * vx - ux * vz
            val nz = ux * vy - uy * vx
            val mx = (a[0] + b[0] + c[0]) / 3 - cx
            val my = (a[1] + b[1] + c[1]) / 3 - cy
            val mz = (a[2] + b[2] + c[2]) / 3 - cz
            assertTrue(nx * mx + ny * my + nz * mz >= -1e-9)
        }
    }

    @Test
    fun `posts stand at the middle of each edge`() {
        assertEquals(listOf(Vec2(0.0, -5.0), Vec2(5.0, 0.0), Vec2(0.0, 5.0), Vec2(-5.0, 0.0)), BoundaryMeshBuilder.postSpots(square))
    }

    @Test
    fun `poles are one mesh of one box each, rising from the ground`() {
        val mesh = BoundaryMeshBuilder.poles(square, BoundaryMeshBuilder.postSpots(square))
        assertEquals(8 * 12, mesh.triangleCount)
        assertEquals(0.0, heights(mesh).min(), EPS)
        assertEquals(OverlayConfig.FLAG_POLE_H_M, heights(mesh).max(), EPS)
    }

    @Test
    fun `a flag sits at its pole's top and shows its own cell on its large faces`() {
        val cell = AtlasCell(0.25f, 0.5f, 0.5f, 0.75f)
        val mesh = BoundaryMeshBuilder.flags(square) { cell }
        assertEquals(4 * 12, mesh.triangleCount)
        assertEquals(OverlayConfig.FLAG_POLE_H_M, heights(mesh).max(), EPS)
        assertEquals(OverlayConfig.FLAG_POLE_H_M - OverlayConfig.FLAG_H_M, heights(mesh).min(), EPS)
        assertTrue(mesh.uvs.indices.step(2).all { mesh.uvs[it] >= 0.25f && mesh.uvs[it] <= 0.5f })
    }

    @Test
    fun `a pin ends in a sphere at the right height, facing outward`() {
        val mesh = OverlayMeshBuilder.pins(listOf(Vec2(1.0, 2.0)))
        assertEquals(OverlayConfig.PIN_POLE_H_M + OverlayConfig.PIN_SPHERE_M, heights(mesh).max(), EPS)
        val sphereOnly =
            MeshData(
                mesh.positions.copyOfRange(24 * 3, mesh.positions.size),
                mesh.normals.copyOfRange(24 * 3, mesh.normals.size),
                mesh.uvs.copyOfRange(24 * 2, mesh.uvs.size),
                mesh.indices.copyOfRange(12 * 3, mesh.indices.size).map { it - 24 }.toIntArray(),
            )
        assertOutward(sphereOnly, 1.0, OverlayConfig.PIN_POLE_H_M, 2.0)
    }

    @Test
    fun `no overlay reaches over 2_5 m`() {
        val pins = OverlayMeshBuilder.pins(square)
        val flags = BoundaryMeshBuilder.flags(square) { AtlasCell(0f, 0f, 1f, 1f) }
        val plus = BoundaryMeshBuilder.plusPlates(square)
        assertTrue(listOf(pins, flags, plus).all { heights(it).max() <= OverlayConfig.MAX_Y_M })
    }

    @Test
    fun `a closed ribbon has one strip per edge and an open line one fewer`() {
        assertEquals(4 * 2, OverlayMeshBuilder.polyline(square, true, 0.06, 0.006).triangleCount)
        assertEquals(3 * 2, OverlayMeshBuilder.polyline(square, false, 0.06, 0.006).triangleCount)
        assertEquals(0, OverlayMeshBuilder.polyline(square.take(1), false, 0.06, 0.006).triangleCount)
    }

    @Test
    fun `a 2_5 m tape has its strip, two ticks and two end discs`() {
        val mesh = OverlayMeshBuilder.tapes(listOf(Measurement(Vec2.ZERO, Vec2(2.5, 0.0))), null)
        assertEquals((1 + 2) * 2 + 2 * 12, mesh.triangleCount)
    }

    @Test
    fun `a tape waiting for its second end shows a disc`() {
        assertEquals(12, OverlayMeshBuilder.tapes(emptyList(), Vec2(1.0, 1.0)).triangleCount)
    }

    @Test
    fun `clearance dashes skip a line of no length`() {
        val mesh = OverlayMeshBuilder.dashes(listOf(Vec2.ZERO to Vec2(1.0, 0.0), Vec2.ZERO to Vec2.ZERO), 0.015, 0.30, 0.20, 0.008)
        assertEquals(2 * 2, mesh.triangleCount)
    }

    @Test
    fun `merged boxes face outward when turned`() {
        val mesh = BoxMeshBuilder.merged(listOf(OrientedBox(1.0, 1.0, 1.0, 3.0, 2.0, 1.0, 33.0)))
        assertOutward(mesh, 3.0, 2.0, 1.0)
    }

    private companion object {
        const val EPS = 1e-5
    }
}
