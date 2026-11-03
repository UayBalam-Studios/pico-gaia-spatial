package com.uaybalam.gaia.core.importing

import com.uaybalam.gaia.core.TestFixtures
import com.uaybalam.gaia.core.geom.Polygon
import com.uaybalam.gaia.core.geom.edgeLength
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

/** FR-37's reference result for §6.8's parcel, in any of the four formats. */
object ParcelAssertions {
    fun parse(name: String) = BoundaryParser.parse(TestFixtures.bytes("/import/$name"), name, emptyList())

    fun assertParcel(result: ImportResult, format: ImportFormat) {
        val ok = result as ImportResult.Ok
        assertEquals(format, ok.format)
        assertEquals(4, ok.vertices.size)
        assertEquals(4, ok.points)
        val sides = ok.vertices.indices.map { ok.vertices.edgeLength(it) }.sorted()
        assertEquals(20.00, sides[0], 0.02)
        assertEquals(20.00, sides[1], 0.02)
        assertEquals(30.00, sides[2], 0.02)
        assertEquals(30.00, sides[3], 0.02)
        assertEquals(599.97, ok.areaM2, 0.30)
        assertEquals("20.000000", String.format(java.util.Locale.US, "%.6f", ok.origin.lat))
        assertEquals("-100.000000", String.format(java.util.Locale.US, "%.6f", ok.origin.lon))
        assertTrue(Polygon(ok.vertices).signedArea() > 0)
    }
}
