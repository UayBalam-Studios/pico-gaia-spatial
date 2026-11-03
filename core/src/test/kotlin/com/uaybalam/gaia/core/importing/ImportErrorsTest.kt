package com.uaybalam.gaia.core.importing

import com.uaybalam.gaia.core.geo.GeoPoint
import com.uaybalam.gaia.core.geo.GeoProjection
import com.uaybalam.gaia.core.geom.Vec2
import org.junit.Assert.assertEquals
import org.junit.Test

/** FR-37's errors (F13's texts). */
class ImportErrorsTest {
    private fun error(result: ImportResult): ImportError = (result as ImportResult.Failed).error

    @Test
    fun `the PRD's bad fixtures`() {
        assertEquals(ImportError.SELF_INTERSECTS, error(ParcelAssertions.parse("selfcross.geojson")))
        assertEquals(ImportError.NO_POLYGON, error(ParcelAssertions.parse("empty.kml")))
        assertEquals(ImportError.TOO_LARGE, error(ParcelAssertions.parse("toolarge.csv")))
    }

    @Test
    fun `three points a centimeter apart are no polygon`() {
        val origin = GeoPoint(20.0, -100.0)
        val rows = listOf(Vec2(0.0, 0.0), Vec2(0.01, 0.0), Vec2(0.0, 0.01)).map { GeoProjection.toGeo(origin, it) }
        val text = "lat,lon\n" + rows.joinToString("\n") { "${it.lat},${it.lon}" }
        assertEquals(ImportError.NO_POLYGON, error(BoundaryParser.parse(text.toByteArray(), "tiny.csv", emptyList())))
    }

    @Test
    fun `six megabytes of text are unreadable`() {
        val big = ByteArray(6_000_000) { 'a'.code.toByte() }
        assertEquals(ImportError.UNREADABLE, error(BoundaryParser.parse(big, "big.csv", emptyList())))
    }

    @Test
    fun `broken JSON is unreadable, and so are bytes that aren't text`() {
        assertEquals(ImportError.UNREADABLE, error(BoundaryParser.parse("{\"type\":".toByteArray(), "x.geojson", emptyList())))
        assertEquals(ImportError.UNREADABLE, error(BoundaryParser.parse(byteArrayOf(0xC3.toByte(), 0x28), "x.csv", emptyList())))
    }

    @Test
    fun `a sliver under a square meter is too small`() {
        val origin = GeoPoint(20.0, -100.0)
        val rows = listOf(Vec2(0.0, 0.0), Vec2(3.0, 0.0), Vec2(3.0, 0.2), Vec2(0.0, 0.2)).map { GeoProjection.toGeo(origin, it) }
        val text = "lat,lon\n" + rows.joinToString("\n") { "${it.lat},${it.lon}" }
        assertEquals(ImportError.TOO_SMALL, error(BoundaryParser.parse(text.toByteArray(), "sliver.csv", emptyList())))
    }
}
