package com.uaybalam.gaia.core.plan

import com.uaybalam.gaia.core.TestFixtures
import com.uaybalam.gaia.core.garden.MarkerId
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.ids.FixedClock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class PlanReducerTest {
    private val clock = FixedClock(1000L)
    private val ctx = TestFixtures.context(clock)
    private val plan = TestFixtures.plan()

    private fun place(start: Plan, x: Double, z: Double, type: String = "bed"): PlanResult =
        PlanReducer.reduce(start, PlanAction.PlaceItem(type, x, z, 0.0, PlaceSource.PINCH), ctx)

    @Test
    fun `places an item with the next uid`() {
        val result = place(plan, 0.0, 0.0)
        assertNull(result.rejection)
        assertEquals("i_00000001", result.newUid)
        assertEquals("i_00000001", result.plan.items.single().uid)
        assertEquals("item_placed", result.events.single().name)
    }

    @Test
    fun `a boundary isn't needed, only range`() {
        assertNull(place(plan, 40.0, -25.0).rejection)
        assertEquals(Rejection.OUT_OF_RANGE, place(plan, 1000.5, 0.0).rejection)
    }

    @Test
    fun `the 201st item is refused`() {
        var current = plan
        repeat(200) { current = place(current, it.toDouble(), 0.0).plan }
        assertEquals(200, current.items.size)
        val refused = place(current, 0.0, 5.0)
        assertEquals(Rejection.MAX_ITEMS, refused.rejection)
        assertEquals("placement_blocked", refused.events.single().name)
        assertEquals("max_items", refused.events.single()["reason"])
    }

    @Test
    fun `raising stops at half a meter`() {
        var current = place(plan, 0.0, 0.0).plan
        val uid = current.items.single().uid
        repeat(25) {
            val result = PlanReducer.reduce(current, PlanAction.RaiseItem(uid, 0.02), ctx)
            assertNull(result.rejection)
            current = result.plan
        }
        assertEquals(0.50, current.items.single().dy, 1e-9)
        assertEquals(Rejection.DY_RANGE, PlanReducer.reduce(current, PlanAction.RaiseItem(uid, 0.02), ctx).rejection)
    }

    @Test
    fun `rotating adds to the yaw and wraps`() {
        val placed = place(plan, 0.0, 0.0).plan
        val uid = placed.items.single().uid
        val turned = PlanReducer.reduce(placed, PlanAction.RotateItem(uid, 90.0), ctx).plan
        assertEquals(90.0, turned.items.single().yawDeg, 0.0)
        val back = PlanReducer.reduce(placed, PlanAction.RotateItem(uid, -15.0), ctx).plan
        assertEquals(345.0, back.items.single().yawDeg, 0.0)
    }

    @Test
    fun `an unknown type is refused`() {
        assertEquals(Rejection.UNKNOWN_TYPE, place(plan, 0.0, 0.0, type = "nope").rejection)
    }

    @Test
    fun `markers must be 3 to 60 m apart`() {
        fun markers(distance: Double) =
            PlanReducer.reduce(plan, PlanAction.SetMarkers(Vec2.ZERO, "Gate", Vec2(distance, 0.0), "Tree"), ctx)
        assertEquals(Rejection.MARKERS_TOO_CLOSE, markers(2.5).rejection)
        assertEquals(Rejection.MARKERS_TOO_FAR, markers(61.0).rejection)
        val accepted = markers(6.0)
        assertNull(accepted.rejection)
        assertEquals(1000L, accepted.plan.updatedAtMs)
        assertEquals("markers_set", accepted.events.single().name)
        assertEquals(6.0, accepted.events.single()["dist"])
    }

    @Test
    fun `a marker label must have 1 to 32 characters`() {
        val tooLong = "x".repeat(33)
        val result = PlanReducer.reduce(plan, PlanAction.SetMarkers(Vec2.ZERO, tooLong, Vec2(6.0, 0.0), "Tree"), ctx)
        assertEquals(Rejection.LABEL_INVALID, result.rejection)
    }

    @Test
    fun `saving anchors or an alignment doesn't touch updatedAt`() {
        val marked = PlanReducer.reduce(plan, PlanAction.SetMarkers(Vec2.ZERO, "Gate", Vec2(6.0, 0.0), "Tree"), ctx).plan
        clock.nowMs = 2000L
        val anchored = PlanReducer.reduce(marked, PlanAction.SetMarkerAnchors("a", "b"), ctx).plan
        assertEquals(1000L, anchored.updatedAtMs)
        assertEquals("a", anchored.site.marker(MarkerId.A)?.anchorId)
        val touched = PlanReducer.reduce(anchored, PlanAction.TouchAligned(1234L), ctx).plan
        assertEquals(1000L, touched.updatedAtMs)
        assertEquals(1234L, touched.site.lastAlignedAtMs)
    }

    @Test
    fun `a rejected action leaves the plan unchanged`() {
        clock.nowMs = 2000L
        val refused = place(plan, 1000.5, 0.0)
        assertSame(plan, refused.plan)
        assertEquals(0L, refused.plan.updatedAtMs)
    }

    @Test
    fun `an accepted content action updates updatedAt`() {
        assertEquals(1000L, place(plan, 0.0, 0.0).plan.updatedAtMs)
    }

    @Test
    fun `moves log how the item moved`() {
        val placed = place(plan, 0.0, 0.0).plan
        val uid = placed.items.single().uid
        val moved = PlanReducer.reduce(placed, PlanAction.MoveItem(uid, 3.0, -4.0, MoveHow.TAP), ctx)
        assertEquals(Vec2(3.0, -4.0), moved.plan.items.single().position)
        assertEquals("tap", moved.events.single()["how"])
        assertEquals(Rejection.NOT_FOUND, PlanReducer.reduce(placed, PlanAction.MoveItem("x", 0.0, 0.0, MoveHow.TAP), ctx).rejection)
    }

    @Test
    fun `clearing an empty plan changes nothing`() {
        assertSame(plan, PlanReducer.reduce(plan, PlanAction.ClearItems, ctx).plan)
        val placed = place(plan, 0.0, 0.0).plan
        val cleared = PlanReducer.reduce(placed, PlanAction.ClearItems, ctx)
        assertEquals(0, cleared.plan.items.size)
        assertEquals(1, cleared.events.single()["count"])
    }

    @Test
    fun `clearing takes the pins too, and keeps the site`() {
        val placed = place(plan, 0.0, 0.0).plan
        val pinned =
            listOf(PinKind.WATER, PinKind.POWER, PinKind.TREE).fold(placed) { p, kind ->
                PlanReducer.reduce(p, PlanAction.AddPin(kind, kind.defaultLabel, 1.0, 1.0), ctx).plan
            }
        assertEquals(3, pinned.pins.size)
        val cleared = PlanReducer.reduce(pinned, PlanAction.ClearItems, ctx)
        assertEquals(0, cleared.plan.items.size)
        assertEquals(0, cleared.plan.pins.size)
        assertEquals(pinned.site, cleared.plan.site)
        assertEquals(pinned.plot, cleared.plan.plot)
        assertEquals(3, cleared.events.single()["pins"])
        // Pins alone are cleared too.
        val onlyPins = PlanReducer.reduce(plan, PlanAction.AddPin(PinKind.GATE, "Gate", 2.0, 2.0), ctx).plan
        assertEquals(0, PlanReducer.reduce(onlyPins, PlanAction.ClearItems, ctx).plan.pins.size)
    }
}
