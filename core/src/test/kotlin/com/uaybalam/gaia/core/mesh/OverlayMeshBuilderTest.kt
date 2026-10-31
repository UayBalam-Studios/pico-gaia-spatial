package com.uaybalam.gaia.core.mesh

import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OverlayMeshBuilderTest {
    @Test
    fun theCheckGridHasSeventeenLinesEachWay() {
        val grid = OverlayMeshBuilder.grid(0.0, 0.0, 4.0, 0.5, 0.01, 0.002)
        assertEquals(68, grid.triangleCount)
        assertEquals(34 * 4, grid.vertexCount)
        assertEquals(4.005f, grid.positions.filterIndexed { i, _ -> i % 3 == 0 }.max(), DELTA)
        assertEquals(0.002f, grid.positions[1], DELTA)
    }

    @Test
    fun theGridFollowsItsCenter() {
        val grid = OverlayMeshBuilder.grid(10.0, -3.0, 4.0, 0.5, 0.01, 0.0)
        val xs = grid.positions.filterIndexed { i, _ -> i % 3 == 0 }
        val zs = grid.positions.filterIndexed { i, _ -> i % 3 == 2 }
        assertEquals(6f, xs.min(), SIZE_DELTA)
        assertEquals(14f, xs.max(), SIZE_DELTA)
        assertEquals(-7f, zs.min(), SIZE_DELTA)
        assertEquals(1f, zs.max(), SIZE_DELTA)
    }

    @Test
    fun aRibbonIsTwoTrianglesAndItsWidth() {
        val ribbon = OverlayMeshBuilder.ribbon(0.0, 0.0, 10.0, 0.0, 0.06, 0.006)
        assertEquals(2, ribbon.triangleCount)
        val zs = ribbon.positions.filterIndexed { i, _ -> i % 3 == 2 }
        assertEquals(0.06f, zs.max() - zs.min(), DELTA)
    }

    @Test
    fun anAngledRibbonKeepsItsWidth() {
        val ribbon = OverlayMeshBuilder.ribbon(1.0, 2.0, 4.0, 6.0, 0.06, 0.0)
        val width =
            hypot(
                (ribbon.positions[0] - ribbon.positions[3]).toDouble(),
                (ribbon.positions[2] - ribbon.positions[5]).toDouble(),
            )
        assertEquals(0.06, width, DELTA.toDouble())
    }

    @Test
    fun aDiscIsOneTrianglePerSegment() {
        val disc = OverlayMeshBuilder.disc(0.0, 0.0, 0.25, 24, 0.0)
        assertEquals(24, disc.triangleCount)
        assertEquals(25, disc.vertexCount)
    }

    @Test
    fun aDashedMeterIsTwoDashes() {
        val dashed = OverlayMeshBuilder.dashedLine(0.0, 0.0, 1.0, 0.0, 0.06, 0.30, 0.20, 0.0)
        assertEquals(4, dashed.triangleCount)
        val xs = dashed.positions.filterIndexed { i, _ -> i % 3 == 0 }.sorted().distinct()
        assertEquals(listOf(0f, 0.30f, 0.50f, 0.80f), xs)
    }

    @Test
    fun aDashPastTheEndIsCut() {
        val dashed = OverlayMeshBuilder.dashedLine(0.0, 0.0, 0.60, 0.0, 0.06, 0.30, 0.20, 0.0)
        assertEquals(4, dashed.triangleCount)
        assertEquals(0.60f, dashed.positions.filterIndexed { i, _ -> i % 3 == 0 }.max(), DELTA)
    }

    @Test
    fun everyOverlayFacesUp() {
        val meshes =
            listOf(
                OverlayMeshBuilder.grid(0.0, 0.0, 1.0, 0.5, 0.01, 0.0),
                OverlayMeshBuilder.ribbon(0.0, 0.0, 3.0, 4.0, 0.06, 0.0),
                OverlayMeshBuilder.disc(0.0, 0.0, 0.25, 24, 0.0),
                OverlayMeshBuilder.dashedLine(0.0, 0.0, 3.0, -4.0, 0.06, 0.30, 0.20, 0.0),
            )
        for (mesh in meshes) {
            for (t in 0 until mesh.triangleCount) assertTrue("triangle $t", faceNormalY(mesh, t) > 0)
        }
    }

    private fun faceNormalY(mesh: MeshData, triangle: Int): Double {
        fun p(index: Int, axis: Int) = mesh.positions[mesh.indices[triangle * 3 + index] * 3 + axis].toDouble()
        val ux = p(1, 0) - p(0, 0)
        val uz = p(1, 2) - p(0, 2)
        val vx = p(2, 0) - p(0, 0)
        val vz = p(2, 2) - p(0, 2)
        return uz * vx - ux * vz
    }

    private companion object {
        const val DELTA = 1e-5f
        const val SIZE_DELTA = 0.01f
    }
}
