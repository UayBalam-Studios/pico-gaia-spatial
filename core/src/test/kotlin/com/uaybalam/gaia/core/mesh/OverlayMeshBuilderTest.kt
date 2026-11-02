package com.uaybalam.gaia.core.mesh

import com.uaybalam.gaia.core.geom.Obb
import com.uaybalam.gaia.core.geom.Vec2
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OverlayMeshBuilderTest {
    @Test
    fun convexPolygonsFaceUp() {
        val square = listOf(Vec2(0.0, 0.0), Vec2(1.0, 0.0), Vec2(1.0, 1.0), Vec2(0.0, 1.0))
        val triangle = listOf(Vec2(5.0, 0.0), Vec2(6.0, 0.0), Vec2(5.0, 1.0))
        val mesh = OverlayMeshBuilder.convex(listOf(square, triangle, listOf(Vec2.ZERO, Vec2(1.0, 1.0))), 0.004)
        assertEquals(3, mesh.triangleCount)
        assertEquals(7, mesh.vertexCount)
        for (t in 0 until mesh.triangleCount) {
            val (a, b, c) = List(3) { mesh.indices[t * 3 + it] }
            val abx = mesh.positions[b * 3] - mesh.positions[a * 3]
            val abz = mesh.positions[b * 3 + 2] - mesh.positions[a * 3 + 2]
            val acx = mesh.positions[c * 3] - mesh.positions[a * 3]
            val acz = mesh.positions[c * 3 + 2] - mesh.positions[a * 3 + 2]
            // The y of (b − a) × (c − a): positive means counterclockwise seen from above.
            assertTrue(abz * acx - abx * acz > 0)
        }
    }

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

    @Test
    fun theAlignedGridSitsOnWholeSteps() {
        val grid = OverlayMeshBuilder.alignedGrid(0.13, -0.2, 1.0, 0.25, 0.01, 0.0)
        // x lines from −0.75 to 1.00 (8), z lines from −1.00 to 0.75 (8).
        assertEquals(16 * 2, grid.triangleCount)
        val xs = grid.positions.filterIndexed { i, _ -> i % 3 == 0 }
        assertTrue(xs.any { kotlin.math.abs(it - (-0.75f + 0.005f)) < DELTA })
        assertTrue(xs.any { kotlin.math.abs(it - (1.00f + 0.005f)) < DELTA })
    }

    @Test
    fun theRingHasItsRadii() {
        val ring = OverlayMeshBuilder.ring(1.0, 2.0, 1.0, 0.8, 48, 0.006)
        assertEquals(96, ring.triangleCount)
        val xs = ring.positions.filterIndexed { i, _ -> i % 3 == 0 }
        assertEquals(2f, xs.max(), DELTA)
        assertEquals(0f, xs.min(), DELTA)
        assertAllFacingUp(ring)
    }

    @Test
    fun theOutlineFollowsTheFootprint() {
        val outline = OverlayMeshBuilder.outline(Obb(Vec2.ZERO, 0.95, 0.55, 90.0), 0.03, 0.005)
        assertEquals(8, outline.triangleCount)
        val xs = outline.positions.filterIndexed { i, _ -> i % 3 == 0 }
        val zs = outline.positions.filterIndexed { i, _ -> i % 3 == 2 }
        assertEquals(0.565f, xs.max(), DELTA)
        assertEquals(0.965f, zs.max(), DELTA)
        assertAllFacingUp(outline)
    }

    @Test
    fun footprintsAreTwoTrianglesEach() {
        val mesh = OverlayMeshBuilder.footprints(listOf(Obb(Vec2.ZERO, 1.0, 1.0, 0.0), Obb(Vec2(5.0, 0.0), 1.0, 1.0, 30.0)), 0.003)
        assertEquals(4, mesh.triangleCount)
        assertAllFacingUp(mesh)
    }

    /** Each triangle's normal, from its winding, points up: counterclockwise seen from above. */
    private fun assertAllFacingUp(mesh: MeshData) {
        for (t in 0 until mesh.triangleCount) {
            val a = mesh.indices[t * 3]
            val b = mesh.indices[t * 3 + 1]
            val c = mesh.indices[t * 3 + 2]
            val p = mesh.positions
            val ux = p[b * 3] - p[a * 3]
            val uz = p[b * 3 + 2] - p[a * 3 + 2]
            val vx = p[c * 3] - p[a * 3]
            val vz = p[c * 3 + 2] - p[a * 3 + 2]
            assertTrue("triangle $t", uz * vx - ux * vz > 0f)
        }
    }

    private companion object {
        const val DELTA = 1e-5f
        const val SIZE_DELTA = 0.01f
    }
}
