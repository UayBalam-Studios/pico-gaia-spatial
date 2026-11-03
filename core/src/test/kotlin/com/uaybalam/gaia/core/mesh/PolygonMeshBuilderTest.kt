package com.uaybalam.gaia.core.mesh

import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.geom.Vec3
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The preview's soil prism (UI-11). */
class PolygonMeshBuilderTest {
    private val lShape =
        listOf(Vec2(0.0, 0.0), Vec2(4.0, 0.0), Vec2(4.0, 2.0), Vec2(2.0, 2.0), Vec2(2.0, 4.0), Vec2(0.0, 4.0))

    @Test
    fun `an L-shaped hexagon makes 20 triangles`() {
        assertEquals(20, PolygonMeshBuilder.prism(lShape, 0.0, 0.07).triangleCount)
    }

    @Test
    fun `a square makes 12`() {
        val square = listOf(Vec2(0.0, 0.0), Vec2(1.0, 0.0), Vec2(1.0, 1.0), Vec2(0.0, 1.0))
        assertEquals(12, PolygonMeshBuilder.prism(square, 0.0, 0.07).triangleCount)
    }

    @Test
    fun `every face points out and runs counterclockwise seen from outside`() {
        // Either orientation of the input gives the same outward faces.
        for (ring in listOf(lShape, lShape.reversed())) {
            val mesh = PolygonMeshBuilder.prism(ring, 0.0, 0.07)
            for (t in 0 until mesh.triangleCount) {
                val (a, b, c) = (0..2).map { corner -> point(mesh, mesh.indices[t * 3 + corner]) }
                val normal = normal(mesh, mesh.indices[t * 3])
                assertTrue(((b - a) cross (c - a)) dot normal > 0)
                if (normal.y == 0.0) {
                    // A side's normal points away from the inside next to it.
                    val mid = (a + b + c) * (1.0 / 3)
                    assertTrue(insideL(mid.x - normal.x * 0.01, mid.z - normal.z * 0.01))
                }
            }
        }
    }

    private fun insideL(x: Double, z: Double): Boolean = (x in 0.0..4.0 && z in 0.0..2.0) || (x in 0.0..2.0 && z in 0.0..4.0)

    private fun point(mesh: MeshData, i: Int) =
        Vec3(mesh.positions[i * 3].toDouble(), mesh.positions[i * 3 + 1].toDouble(), mesh.positions[i * 3 + 2].toDouble())

    private fun normal(mesh: MeshData, i: Int) =
        Vec3(mesh.normals[i * 3].toDouble(), mesh.normals[i * 3 + 1].toDouble(), mesh.normals[i * 3 + 2].toDouble())
}
