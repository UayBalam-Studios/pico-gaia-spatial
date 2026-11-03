package com.uaybalam.gaia.core.importing

import org.junit.Assert.assertEquals
import org.junit.Test

class KmlReaderTest {
    @Test
    fun `the parcel, with newlines between tuples`() {
        ParcelAssertions.assertParcel(ParcelAssertions.parse("parcel.kml"), ImportFormat.KML)
    }

    @Test
    fun `a LinearRing outside a Polygon, then a LineString`() {
        val ring = "<kml><LinearRing><coordinates>1,2 3,4\n5,6,7</coordinates></LinearRing></kml>"
        assertEquals(listOf(2.0, 4.0, 6.0), KmlReader.read(ring).map { it.lat })
        val line = "<kml><LineString><coordinates> -1.5,2.5 </coordinates></LineString></kml>"
        assertEquals(-1.5, KmlReader.read(line).single().lon, 0.0)
    }

    @Test
    fun `the outer boundary wins over inner ones`() {
        val text =
            "<Polygon><innerBoundaryIs><LinearRing><coordinates>9,9 9,9 9,9</coordinates></LinearRing></innerBoundaryIs>" +
                "<outerBoundaryIs><LinearRing><coordinates>1,1 2,2 3,3</coordinates></LinearRing></outerBoundaryIs></Polygon>"
        assertEquals(listOf(1.0, 2.0, 3.0), KmlReader.read(text).map { it.lon })
    }
}
