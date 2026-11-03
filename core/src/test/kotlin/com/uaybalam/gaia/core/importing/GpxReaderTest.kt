package com.uaybalam.gaia.core.importing

import org.junit.Assert.assertEquals
import org.junit.Test

class GpxReaderTest {
    @Test
    fun `the parcel's track, not closed`() {
        ParcelAssertions.assertParcel(ParcelAssertions.parse("parcel.gpx"), ImportFormat.GPX)
    }

    @Test
    fun `route points, then waypoints, with attributes in any order`() {
        val route = "<gpx><rte><rtept lon='-1.0' lat='2.0'/><rtept lat=\"3.0\" lon=\"-4.0\"/></rte><wpt lat=\"9\" lon=\"9\"/></gpx>"
        assertEquals(listOf(2.0, 3.0), GpxReader.read(route).map { it.lat })
        val waypoints = "<gpx><wpt lat=\"1\" lon=\"2\"/><wpt lat=\"3\" lon=\"4\"/></gpx>"
        assertEquals(2, GpxReader.read(waypoints).size)
    }

    @Test
    fun `only the first track counts`() {
        val two = "<gpx><trk><trkpt lat=\"1\" lon=\"1\"/></trk><trk><trkpt lat=\"2\" lon=\"2\"/><trkpt lat=\"3\" lon=\"3\"/></trk></gpx>"
        assertEquals(1, GpxReader.read(two).size)
    }
}
