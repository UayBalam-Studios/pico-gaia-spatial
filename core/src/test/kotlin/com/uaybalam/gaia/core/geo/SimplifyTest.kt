package com.uaybalam.gaia.core.geo

import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.importing.BoundaryParser
import com.uaybalam.gaia.core.importing.ImportResult
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** FR-37's simplification: §6.8's 200-point circle. */
class SimplifyTest {
    @Test
    fun `a 200-point circle drops to at most 64 points and keeps its area`() {
        val origin = GeoPoint(20.0, -100.0)
        val points =
            (0 until CIRCLE_POINTS).map {
                val a = 2 * PI * it / CIRCLE_POINTS
                GeoProjection.toGeo(origin, Vec2(RADIUS_M * cos(a), RADIUS_M * sin(a)))
            }
        val gpx = "<gpx><trk><trkseg>" + points.joinToString("") { "<trkpt lat=\"${it.lat}\" lon=\"${it.lon}\"/>" } + "</trkseg></trk></gpx>"
        val result = BoundaryParser.parse(gpx.toByteArray(), "circle.gpx", emptyList()) as ImportResult.Ok
        assertTrue(result.points <= 64)
        assertEquals(1256.64, result.areaM2, 12.57)
    }

    @Test
    fun `a ring already small enough is left alone`() {
        val square = listOf(Vec2(0.0, 0.0), Vec2(1.0, 0.0), Vec2(1.0, 1.0), Vec2(0.0, 1.0))
        assertEquals(square, Simplify.ring(square))
    }

    private companion object {
        const val CIRCLE_POINTS = 200
        const val RADIUS_M = 20.0
    }
}
