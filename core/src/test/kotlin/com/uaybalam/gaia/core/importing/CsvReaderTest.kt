package com.uaybalam.gaia.core.importing

import org.junit.Assert.assertEquals
import org.junit.Test

class CsvReaderTest {
    @Test
    fun `the parcel with a lat,lon header`() {
        ParcelAssertions.assertParcel(ParcelAssertions.parse("parcel.csv"), ImportFormat.CSV)
    }

    @Test
    fun `semicolons with a latitude and longitude header and decimal commas`() {
        val text = "latitude;longitude\n19,9999478;-100,0001632\n19,9998777;-99,9998863\n20,0000522;-99,9998368\n20,0001223;-100,0001137\n"
        ParcelAssertions.assertParcel(BoundaryParser.parse(text.toByteArray(), "parcel.csv", emptyList()), ImportFormat.CSV)
    }

    @Test
    fun `a header picks its columns, in any order`() {
        val text = "name,lng,lat\nA,-100.5,20.25\nB,-100.6,20.35\n"
        val points = CsvReader.read(text)
        assertEquals(listOf(20.25, 20.35), points.map { it.lat })
        assertEquals(listOf(-100.5, -100.6), points.map { it.lon })
    }

    @Test
    fun `without a header column 1 is the latitude, and words are skipped`() {
        val points = CsvReader.read("20.1,-100.1\nnot,numbers\n20.2,-100.2\n")
        assertEquals(listOf(20.1, 20.2), points.map { it.lat })
    }
}
