package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.TestFixtures
import com.uaybalam.gaia.core.config.OverlayConfig
import com.uaybalam.gaia.core.config.ShadowConfig
import com.uaybalam.gaia.core.geom.Obb
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.mesh.AtlasCell
import com.uaybalam.gaia.core.mesh.BoundaryMeshBuilder
import com.uaybalam.gaia.core.mesh.GmeshCodec
import com.uaybalam.gaia.core.mesh.MeshData
import com.uaybalam.gaia.core.mesh.OverlayMeshBuilder
import com.uaybalam.gaia.core.plan.Measurement
import com.uaybalam.gaia.core.sun.SunAngles
import com.uaybalam.gaia.core.sun.SunDirection
import java.io.File
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import org.junit.Assert.assertTrue
import org.junit.Test

/** SP-14: a worst-case plan's overlays stay under 2.5 m, and its shadows within their length cap. */
class OverlayLimitsTest {
    private val meta = GmeshCodec.parseMeta(File(System.getProperty("assetsDir"), "models/meta.json").readText())!!
    private val types = TestFixtures.liveCatalog.items
    private val corners =
        List(64) { i ->
            val a = 2 * Math.PI * i / 64
            Vec2(30 * cos(a), 30 * sin(a))
        }
    private val footprints =
        List(200) { i ->
            val type = types[i % types.size]
            Obb(Vec2((i % 20 - 10) * 3.0, (i / 20 - 5) * 3.0), type.footprintW / 2, type.footprintD / 2, (i * 37 % 360).toDouble())
        }

    private fun assertLow(name: String, mesh: MeshData) {
        for (i in 1 until mesh.positions.size step 3) {
            assertTrue("$name: y ${mesh.positions[i]}", mesh.positions[i] <= MAX_Y_M)
        }
    }

    @Test
    fun `no overlay reaches above 2_5 m`() {
        val posts = BoundaryMeshBuilder.postSpots(corners)
        val pins = List(50) { Vec2(it * 0.5, 2.0) }
        val tapes = List(20) { Measurement(Vec2(it.toDouble(), 0.0), Vec2(it.toDouble(), 40.0)) }
        val cell = AtlasCell(0f, 0f, 1f, 1f)
        assertLow("ribbon", OverlayMeshBuilder.polyline(corners, true, OverlayConfig.RIBBON_WIDTH_M, OverlayConfig.RIBBON_LIFT_M))
        assertLow("poles", BoundaryMeshBuilder.poles(corners, posts))
        assertLow("flags", BoundaryMeshBuilder.flags(corners) { cell })
        assertLow("plates", BoundaryMeshBuilder.plusPlates(posts))
        assertLow("tapes", OverlayMeshBuilder.tapes(tapes, Vec2.ZERO))
        assertLow("pins", OverlayMeshBuilder.pins(pins))
        assertLow("outlines", OverlayMeshBuilder.outlines(footprints, OverlayConfig.OUTLINE_WIDTH_M, OverlayConfig.WARNING_OUTLINE_LIFT_M))
        assertLow(
            "clearances",
            OverlayMeshBuilder.dashes(
                footprints.take(3).map { it.center to it.center + Vec2(4.0, 0.0) },
                OverlayConfig.CLEARANCE_WIDTH_M,
                OverlayConfig.DASH_M,
                OverlayConfig.GAP_M,
                OverlayConfig.CLEARANCE_LIFT_M,
            ),
        )
        assertLow("contact shadows", OverlayMeshBuilder.footprints(footprints, ShadowConfig.CONTACT_LIFT_M))
    }

    @Test
    fun `sun shadows stay on the ground, within the cap and the triangle budget`() {
        val casters =
            footprints.mapIndexed { i, footprint -> ShadowCaster(meta.getValue(types[i % types.size].id).hull, 0.50, footprint) }
        for (azimuth in listOf(0.0, 73.0, 180.0, 291.0)) {
            val sun = SunDirection.inPlan(SunAngles(azimuth, ShadowConfig.MIN_ELEV_DEG + 0.01), 0.0)
            val polygons = casters.map { ShadowMath.polygon(it, sun) }
            polygons.forEachIndexed { i, polygon ->
                val footprint = footprints[i]
                val hull = casters[i].hull
                val reach = hull.maxOf { hypot(it.x, it.z) }.coerceAtLeast(hypot(footprint.halfW, footprint.halfD))
                val longest = polygon.maxOf { it.distanceTo(footprint.center) }
                assertTrue("$i: $longest m", longest <= ShadowConfig.MAX_LEN_M + reach + EPS)
                assertTrue("$i: ${polygon.size} corners", polygon.size - 2 <= MAX_TRIANGLES)
            }
            val mesh = OverlayMeshBuilder.convex(polygons, ShadowConfig.LIFT_M)
            for (i in 1 until mesh.positions.size step 3) {
                assertTrue(mesh.positions[i] == ShadowConfig.LIFT_M.toFloat())
            }
        }
    }

    private companion object {
        const val MAX_Y_M = 2.5f
        const val MAX_TRIANGLES = 64
        const val EPS = 1e-6
    }
}
