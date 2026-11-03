package com.uaybalam.gaia.core.importing

import org.junit.Assert.assertEquals
import org.junit.Test

class GeoJsonReaderTest {
    private val ring = "[[-100.0001632,19.9999478],[-99.9998863,19.9998777],[-99.9998368,20.0000522],[-100.0001137,20.0001223],[-100.0001632,19.9999478]]"

    private fun parse(text: String, name: String = "parcel.json") = BoundaryParser.parse(text.toByteArray(), name, emptyList())

    @Test
    fun `the parcel as a FeatureCollection`() {
        ParcelAssertions.assertParcel(ParcelAssertions.parse("parcel.geojson"), ImportFormat.GEOJSON)
    }

    @Test
    fun `a bare Polygon, a Feature and a MultiPolygon`() {
        ParcelAssertions.assertParcel(parse("{\"type\":\"Polygon\",\"coordinates\":[$ring]}"), ImportFormat.GEOJSON)
        ParcelAssertions.assertParcel(
            parse("{\"type\":\"Feature\",\"properties\":{},\"geometry\":{\"type\":\"Polygon\",\"coordinates\":[$ring]}}"),
            ImportFormat.GEOJSON,
        )
        ParcelAssertions.assertParcel(parse("{\"type\":\"MultiPolygon\",\"coordinates\":[[$ring]]}"), ImportFormat.GEOJSON)
    }

    @Test
    fun `a collection's first polygon feature, past points`() {
        val text =
            "{\"type\":\"FeatureCollection\",\"features\":[{\"type\":\"Feature\",\"geometry\":{\"type\":\"Point\",\"coordinates\":[0,0]}}," +
                "{\"type\":\"Feature\",\"geometry\":{\"type\":\"Polygon\",\"coordinates\":[$ring]}}]}"
        assertEquals(5, GeoJsonReader.read(text).size)
    }

    @Test
    fun `content without an extension is read by its leading brace`() {
        assertEquals(ImportFormat.GEOJSON, BoundaryParser.formatOf("download", "  {\"type\":\"Polygon\"}"))
    }
}
