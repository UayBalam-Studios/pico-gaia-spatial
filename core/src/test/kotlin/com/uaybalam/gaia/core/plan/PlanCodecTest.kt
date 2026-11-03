package com.uaybalam.gaia.core.plan

import com.uaybalam.gaia.core.garden.MarkerId
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.money.Region
import com.uaybalam.gaia.core.units.UnitSystem
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanCodecTest {
    private fun fixture(name: String): String = javaClass.getResource("/plan/$name")!!.readText()

    private fun read(name: String): Plan = (PlanCodec.decode(fixture(name)) as PlanRead.Ok).plan

    @Test
    fun `the DATA-03 example round-trips with the same field order`() {
        val plan = read("plan_v1.json")
        val encoded = PlanCodec.encode(plan)
        assertEquals(plan, (PlanCodec.decode(encoded) as PlanRead.Ok).plan)
        // A parsed tree prints its fields in file order and its numbers as written. The file predates Phase 6's view
        // fields, so a write adds them at the end of `map` with the defaults it read.
        val written = fixture("plan_v1.json").replace("\"northUp\":false}", "\"northUp\":false,\"azimuthDeg\":52.0,\"elevationDeg\":33.0}")
        assertEquals(Json.parseToJsonElement(written).toString(), Json.parseToJsonElement(encoded).toString())
    }

    @Test
    fun `the DATA-03 example reads every field`() {
        val plan = read("plan_v1.json")
        assertEquals("p_3fa9c2d01b7e", plan.id)
        assertEquals("My homestead", plan.name)
        assertEquals(UnitSystem.METRIC, plan.units)
        assertEquals(Region.MX, plan.region)
        assertEquals(PlotShape.POLYGON, plan.plot.shape)
        assertEquals(PlotSource.WALKED, plan.plot.source)
        assertEquals(Vec2(14.62, 9.8), plan.plot.vertices[2])
        assertEquals("6f1c2e9a-8b47-4d3e-9a51-0c7d2b8e4f10", plan.site.marker(MarkerId.A)?.anchorId)
        assertNull(plan.site.marker(MarkerId.B)?.anchorId)
        assertEquals(PlacedItem("i_0a1b2c3d", "bed", 3.0, 4.5, 90.0, 0.0), plan.items.single())
        assertEquals(Pin("n_5e6f7a8b", PinKind.WATER, "Water spigot", 0.4, 9.6), plan.pins.single())
        assertEquals(Measurement(Vec2.ZERO, Vec2(14.62, 9.8)), plan.measurements.single())
        assertEquals(600, plan.sun.minuteOfDay)
        assertEquals(7.31, plan.map.centerX, 0.0)
    }

    @Test
    fun `a plan with no boundary and no markers reads`() {
        val plan = read("plan_noboundary.json")
        assertEquals(PlotShape.NONE, plan.plot.shape)
        assertTrue(plan.plot.vertices.isEmpty())
        assertTrue(plan.site.markers.isEmpty())
        assertNull(plan.site.lastAlignedAtMs)
        assertEquals(2, plan.items.size)
        assertEquals(UnitSystem.IMPERIAL, plan.units)
    }

    @Test
    fun `unknown fields are ignored`() {
        val plan = read("plan_unknown_field.json")
        assertEquals("Unknown field", plan.name)
        assertEquals(Region.UK, plan.region)
        assertEquals(1, plan.items.size)
    }

    @Test
    fun `a higher version is refused`() {
        assertEquals(PlanRead.TooNew(2), PlanCodec.decode(fixture("plan_v2.json")))
    }

    @Test
    fun `truncated JSON is the corrupt signal`() {
        assertTrue(PlanCodec.decode(fixture("plan_corrupt.json")) is PlanRead.Corrupt)
    }

    @Test
    fun `other invalid files are corrupt, naming the field`() {
        fun reason(text: String) = (PlanCodec.decode(text) as PlanRead.Corrupt).reason
        val good = fixture("plan_noboundary.json")
        assertTrue(reason("""{"schema":"x","version":1}""").startsWith("schema"))
        assertTrue(reason("""{"schema":"gaia.plan"}""").startsWith("version"))
        assertTrue(reason("[1,2,3]").isNotEmpty())
        assertTrue(reason(good.replace("\"region\":\"US\"", "\"region\":\"FR\"")).startsWith("region"))
        assertTrue(reason(good.replace("\"name\":\"Back field\"", "\"name\":\"  \"")).startsWith("name"))
        assertTrue(reason(good.replace("\"id\":\"p_noboundary01\"", "\"id\":\"../../etc\"")).startsWith("id"))
        assertTrue(PlanCodec.decode(good.replace("2026-10-23T21:40:00Z", "yesterday")) is PlanRead.Corrupt)
    }

    @Test
    fun `markers are none, or exactly A and B`() {
        val marker = """{"id":"A","x":0.0,"z":0.0,"label":"Gate","anchorId":null}"""
        val text = fixture("plan_noboundary.json").replace("\"markers\":[]", "\"markers\":[$marker]")
        assertTrue((PlanCodec.decode(text) as PlanRead.Corrupt).reason.startsWith("site.markers"))
    }

    @Test
    fun `a 200-item, 50-pin plan round-trips`() {
        val plan =
            read("plan_noboundary.json").copy(
                items = List(200) { PlacedItem("i_$it", "bed", it * 0.25, -it * 0.5, it * 15.0 % 360, 0.02) },
                pins = List(50) { Pin("n_$it", PinKind.entries[it % PinKind.entries.size], "Pin $it", it * 0.1, it * 0.2) },
            )
        assertEquals(plan, (PlanCodec.decode(PlanCodec.encode(plan)) as PlanRead.Ok).plan)
    }

    @Test
    fun `milliseconds survive`() {
        val plan = read("plan_noboundary.json").copy(updatedAtMs = 1_792_000_000_123L)
        assertEquals(1_792_000_000_123L, (PlanCodec.decode(PlanCodec.encode(plan)) as PlanRead.Ok).plan.updatedAtMs)
    }
}
