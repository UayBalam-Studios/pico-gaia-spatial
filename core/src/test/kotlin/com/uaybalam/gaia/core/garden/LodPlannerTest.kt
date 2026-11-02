package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.plan.PlacedItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LodPlannerTest {
    @Test
    fun `matches FR-29's references`() {
        assertEquals(LodState.NEAR, LodPlanner.next(LodState.NEAR, 25.5))
        assertEquals(LodState.PH, LodPlanner.next(LodState.PH, 25.5))
        assertEquals(LodState.PH, LodPlanner.next(LodState.NEAR, 26.1))
        assertEquals(LodState.NEAR, LodPlanner.next(LodState.PH, 23.9))
        assertEquals(LodState.HIDDEN, LodPlanner.next(LodState.PH, 61.1))
        assertEquals(LodState.PH, LodPlanner.next(LodState.HIDDEN, 58.9))
    }

    @Test
    fun `a hidden item stays hidden inside the band`() {
        assertEquals(LodState.HIDDEN, LodPlanner.next(LodState.HIDDEN, 59.5))
        assertEquals(LodState.PH, LodPlanner.next(LodState.PH, 60.5))
    }

    @Test
    fun `a jump skips the state between`() {
        assertEquals(LodState.HIDDEN, LodPlanner.next(LodState.NEAR, 80.0))
        assertEquals(LodState.NEAR, LodPlanner.next(LodState.HIDDEN, 2.0))
    }

    @Test
    fun `counts change only when an item crosses`() {
        val planner = LodPlanner()
        val items = listOf(PlacedItem("a", "bed", 0.0, 0.0, 0.0), PlacedItem("b", "bed", 0.0, 40.0, 0.0), PlacedItem("c", "bed", 0.0, 80.0, 0.0))
        val first = planner.evaluate(items, Vec2.ZERO)
        assertEquals(1, first.near)
        assertEquals(1, first.ph)
        assertEquals(1, first.hidden)
        assertTrue(first.changed)
        assertTrue(first.countsChanged)
        val same = planner.evaluate(items, Vec2.ZERO)
        assertFalse(same.changed)
        assertFalse(same.countsChanged)
    }

    @Test
    fun `an item's state follows it across evaluations`() {
        val planner = LodPlanner()
        val items = listOf(PlacedItem("a", "bed", 0.0, 0.0, 0.0))
        assertEquals(LodState.PH, planner.evaluate(items, Vec2(30.0, 0.0)).states["a"])
        assertEquals(LodState.PH, planner.evaluate(items, Vec2(24.5, 0.0)).states["a"])
        assertEquals(LodState.NEAR, planner.evaluate(items, Vec2(23.5, 0.0)).states["a"])
    }

    @Test
    fun `a deleted item stops counting`() {
        val planner = LodPlanner()
        planner.evaluate(listOf(PlacedItem("a", "bed", 0.0, 0.0, 0.0), PlacedItem("b", "bed", 1.0, 0.0, 0.0)), Vec2.ZERO)
        val after = planner.evaluate(listOf(PlacedItem("a", "bed", 0.0, 0.0, 0.0)), Vec2.ZERO)
        assertEquals(1, after.near)
        assertTrue(after.countsChanged)
    }
}
