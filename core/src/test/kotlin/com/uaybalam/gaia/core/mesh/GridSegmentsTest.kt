package com.uaybalam.gaia.core.mesh

import com.uaybalam.gaia.core.geom.Vec2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The grid kept to the garden's bounds (2026-11-27). */
class GridSegmentsTest {
    private val square = listOf(Vec2(0.0, 0.0), Vec2(2.0, 0.0), Vec2(2.0, 2.0), Vec2(0.0, 2.0))

    @Test
    fun `lines on the snap steps stop at the bounds`() {
        val segments = OverlayMeshBuilder.gridSegments(square, 0.5, 300)
        // x = 0, 0.5, 1, 1.5 and z the same; the far sides are the outline's, so their lines don't double them.
        assertEquals(8, segments.size)
        for ((a, b) in segments) {
            for (p in listOf(a, b)) assertTrue(p.x in -EPS..2.0 + EPS && p.z in -EPS..2.0 + EPS)
        }
        val atOne = segments.first { (a, b) -> a.x == 1.0 && b.x == 1.0 }
        assertEquals(0.0, atOne.first.z, EPS)
        assertEquals(2.0, atOne.second.z, EPS)
    }

    @Test
    fun `lines stay on whole multiples of the step wherever the bounds are`() {
        val shifted = square.map { Vec2(it.x + 0.3, it.z - 0.2) }
        val xs = OverlayMeshBuilder.gridSegments(shifted, 0.5, 300).filter { (a, b) -> a.x == b.x }.map { it.first.x }
        assertEquals(listOf(0.5, 1.0, 1.5, 2.0), xs)
    }

    @Test
    fun `a concave boundary splits a line into its inside stretches`() {
        // A U open at the top: x from 0 to 3, with a notch from x 1 to 2 down to z 1.
        val u = listOf(Vec2(0.0, 0.0), Vec2(3.0, 0.0), Vec2(3.0, 3.0), Vec2(2.0, 3.0), Vec2(2.0, 1.0), Vec2(1.0, 1.0), Vec2(1.0, 3.0), Vec2(0.0, 3.0))
        val across = OverlayMeshBuilder.gridSegments(u, 1.0, 300).filter { (a, b) -> a.z == 2.0 && b.z == 2.0 }
        assertEquals(2, across.size)
        assertEquals(0.0, across[0].first.x, EPS)
        assertEquals(1.0, across[0].second.x, EPS)
        assertEquals(2.0, across[1].first.x, EPS)
        assertEquals(3.0, across[1].second.x, EPS)
    }

    @Test
    fun `a wide garden skips snap lines to stay under the cap`() {
        val big = listOf(Vec2(0.0, 0.0), Vec2(100.0, 0.0), Vec2(100.0, 100.0), Vec2(0.0, 100.0))
        val segments = OverlayMeshBuilder.gridSegments(big, 0.25, 300)
        // 400 steps across is over 300, so every second line: x = 0, 0.5 … 99.5 and the same for z.
        assertEquals(400, segments.size)
        assertTrue(segments.all { (a, _) -> (a.x * 2) % 1.0 == 0.0 && (a.z * 2) % 1.0 == 0.0 })
    }

    @Test
    fun `the mesh has a quad per segment`() {
        val mesh = OverlayMeshBuilder.clippedGrid(square, 0.5, 0.01, 0.0, 300)
        assertEquals(16, mesh.triangleCount)
    }

    @Test
    fun `no polygon, no lines`() {
        assertTrue(OverlayMeshBuilder.gridSegments(emptyList(), 0.5, 300).isEmpty())
    }

    private companion object {
        const val EPS = 1e-9
    }
}
