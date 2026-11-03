package com.uaybalam.gaia.core.geo

import com.uaybalam.gaia.core.TestFixtures
import com.uaybalam.gaia.core.geom.Polygon
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.geom.edgeLength
import com.uaybalam.gaia.core.importing.BoundaryParser
import com.uaybalam.gaia.core.importing.ImportResult
import org.junit.Assert.assertEquals
import org.junit.Test

/** FR-37's projection references (§6.8's parcel). */
class GeoProjectionTest {
    private val corners =
        listOf(
            GeoPoint(19.9999478, -100.0001632),
            GeoPoint(19.9998777, -99.9998863),
            GeoPoint(20.0000522, -99.9998368),
            GeoPoint(20.0001223, -100.0001137),
        )

    @Test
    fun `the parcel's sides, area and origin`() {
        val projected = GeoProjection.project(corners)
        assertEquals(20.0, projected.origin.lat, 1e-9)
        assertEquals(-100.0, projected.origin.lon, 1e-9)
        val sides = projected.points.indices.map { projected.points.edgeLength(it) }
        assertEquals(30.00, sides[0], 0.02)
        assertEquals(20.00, sides[1], 0.02)
        assertEquals(30.00, sides[2], 0.02)
        assertEquals(20.00, sides[3], 0.02)
        assertEquals(599.97, Polygon(projected.points).area(), 0.30)
    }

    @Test
    fun `a 400 x 250 m rectangle round trips within a centimeter`() {
        val origin = GeoPoint(40.0, -98.0)
        val rect = listOf(Vec2(-200.0, -125.0), Vec2(200.0, -125.0), Vec2(200.0, 125.0), Vec2(-200.0, 125.0))
        val geo = rect.map { GeoProjection.toGeo(origin, it) }
        val back = geo.map { GeoProjection.toPlan(origin, it) }
        rect.zip(back).forEach { (a, b) -> assertEquals(0.0, a.distanceTo(b), 0.01) }
        val projected = GeoProjection.project(geo)
        rect.zip(projected.points).forEach { (a, b) -> assertEquals(0.0, a.distanceTo(b), 0.01) }
    }

    @Test
    fun `an import is centered on the current boundary, or on the origin`() {
        val bytes = TestFixtures.bytes("/import/parcel.csv")
        val free = BoundaryParser.parse(bytes, "parcel.csv", emptyList()) as ImportResult.Ok
        val center = Polygon(free.vertices).centroid()
        assertEquals(0.0, center.x, 1e-9)
        assertEquals(0.0, center.z, 1e-9)
        val current = listOf(Vec2(0.0, 0.0), Vec2(12.0, 0.0), Vec2(12.0, 8.0), Vec2(0.0, 8.0))
        val moved = BoundaryParser.parse(bytes, "parcel.csv", current) as ImportResult.Ok
        val movedCenter = Polygon(moved.vertices).centroid()
        assertEquals(6.0, movedCenter.x, 1e-9)
        assertEquals(4.0, movedCenter.z, 1e-9)
    }
}
