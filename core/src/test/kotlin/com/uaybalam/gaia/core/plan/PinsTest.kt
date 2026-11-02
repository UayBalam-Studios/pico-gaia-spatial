package com.uaybalam.gaia.core.plan

import com.uaybalam.gaia.core.TestFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PinsTest {
    private val ctx = TestFixtures.context()
    private val plan = TestFixtures.plan()

    private fun added(): PlanResult = PlanReducer.reduce(plan, PlanAction.AddPin(PinKind.WATER, PinKind.WATER.defaultLabel, 0.404, 7.596), ctx)

    @Test
    fun `each kind has its default label`() {
        assertEquals("Water spigot", PinKind.WATER.defaultLabel)
        assertEquals("Power outlet", PinKind.POWER.defaultLabel)
        assertEquals("Tree", PinKind.TREE.defaultLabel)
        assertEquals("Utility line", PinKind.UTILITY.defaultLabel)
        assertEquals("Gate", PinKind.GATE.defaultLabel)
        assertEquals("Pin", PinKind.OTHER.defaultLabel)
    }

    @Test
    fun `a pin rounds to 1 cm and says what it is`() {
        val result = added()
        val pin = result.plan.pins.single()
        assertEquals(0.40, pin.x, EPS)
        assertEquals(7.60, pin.z, EPS)
        assertEquals(pin.uid, result.newPinUid)
        val event = result.events.single()
        assertEquals("pin_added", event.name)
        assertEquals(pin.uid, event["uid"])
        assertEquals(PinKind.WATER, event["kind"])
    }

    @Test
    fun `a blank or 33-character label is refused`() {
        val first = added().plan
        val uid = first.pins.single().uid
        assertEquals(Rejection.LABEL_INVALID, PlanReducer.reduce(first, PlanAction.RenamePin(uid, "  "), ctx).rejection)
        assertEquals(Rejection.LABEL_INVALID, PlanReducer.reduce(first, PlanAction.RenamePin(uid, "x".repeat(33)), ctx).rejection)
    }

    @Test
    fun `a good label is trimmed and logged`() {
        val first = added().plan
        val uid = first.pins.single().uid
        val renamed = PlanReducer.reduce(first, PlanAction.RenamePin(uid, " Spigot by the porch "), ctx)
        assertEquals("Spigot by the porch", renamed.plan.pins.single().label)
        assertEquals("pin_renamed", renamed.events.single().name)
    }

    @Test
    fun `the 51st pin is refused`() {
        val full = plan.copy(pins = List(50) { Pin("n_$it", PinKind.OTHER, "Pin", 0.0, 0.0) })
        val result = PlanReducer.reduce(full, PlanAction.AddPin(PinKind.TREE, "Tree", 1.0, 1.0), ctx)
        assertEquals(Rejection.MAX_PINS, result.rejection)
        assertEquals(50, result.plan.pins.size)
    }

    @Test
    fun `deleting removes it and reports it`() {
        val first = added().plan
        val uid = first.pins.single().uid
        val result = PlanReducer.reduce(first, PlanAction.DeletePin(uid), ctx)
        assertTrue(result.plan.pins.isEmpty())
        assertEquals("pin_deleted", result.events.single().name)
        assertEquals(Rejection.NOT_FOUND, PlanReducer.reduce(result.plan, PlanAction.DeletePin(uid), ctx).rejection)
    }

    private companion object {
        const val EPS = 1e-9
    }
}
