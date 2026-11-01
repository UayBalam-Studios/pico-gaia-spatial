package com.uaybalam.gaia.core.plan

import com.uaybalam.gaia.core.TestFixtures
import com.uaybalam.gaia.core.garden.MarkerId
import com.uaybalam.gaia.core.geom.Vec2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IndexCodecTest {
    private val index =
        PlanIndex(
            currentId = "p_a",
            plans =
                listOf(
                    PlanIndexEntry("p_a", "My homestead", 1_792_000_000_000L, 3, 340.5, "bed"),
                    PlanIndexEntry("p_b", "Plan 2", 1_792_000_001_000L, 0, null, null),
                ),
            orphanAnchors = listOf(OrphanAnchor(MarkerId.B, "6f1c2e9a-8b47-4d3e-9a51-0c7d2b8e4f10")),
        )

    @Test
    fun `round trip`() {
        assertEquals(index, IndexCodec.decode(IndexCodec.encode(index)))
    }

    @Test
    fun `the fields are in DATA-03's order`() {
        val text = IndexCodec.encode(PlanIndex("p_a", listOf(PlanIndexEntry("p_a", "My homestead", 0L, 0, null))))
        assertEquals(
            """{"schema":"gaia.index","version":1,"currentId":"p_a","plans":[{"id":"p_a","name":"My homestead",""" +
                """"updatedAt":"1970-01-01T00:00:00Z","itemCount":0,"areaM2":null,"firstType":null}],"orphanAnchors":[]}""",
            text,
        )
    }

    @Test
    fun `unknown fields are ignored`() {
        val text =
            """{"schema":"gaia.index","version":1,"currentId":"p_a","later":true,"plans":[{"id":"p_a","name":"A",""" +
                """"updatedAt":"2026-10-23T21:55:12Z","itemCount":2,"areaM2":null,"thumb":"x"}]}"""
        val read = IndexCodec.decode(text)!!
        assertEquals("p_a", read.currentId)
        assertEquals(2, read.plans.single().itemCount)
        assertNull(read.plans.single().firstType)
    }

    @Test
    fun `areaM2 is null without a boundary`() {
        val empty = TestFixtures.plan()
        assertNull(PlanIndexEntry.of(empty).areaM2)
        val square = listOf(Vec2(0.0, 0.0), Vec2(10.0, 0.0), Vec2(10.0, 5.0), Vec2(0.0, 5.0))
        assertEquals(50.0, PlanIndexEntry.of(empty.copy(plot = Plot(vertices = square))).areaM2!!, 1e-9)
    }

    @Test
    fun `an entry takes the plan's first item type and count`() {
        val plan =
            TestFixtures.plan().copy(
                items = listOf(PlacedItem("i_1", "tomato", 0.0, 0.0, 0.0), PlacedItem("i_2", "bed", 1.0, 0.0, 0.0)),
            )
        val entry = PlanIndexEntry.of(plan)
        assertEquals("tomato", entry.firstType)
        assertEquals(2, entry.itemCount)
    }

    @Test
    fun `a broken index is the corrupt signal`() {
        assertNull(IndexCodec.decode("""{"schema":"gaia.index","version":1,"plans":[{"id":"p_a""""))
        assertNull(IndexCodec.decode("""{"schema":"other","version":1}"""))
        assertNull(IndexCodec.decode("""{"schema":"gaia.index","version":2}"""))
        assertNull(IndexCodec.decode("""{"schema":"gaia.index","version":1,"orphanAnchors":[{"marker":"C","id":"x"}]}"""))
    }
}
