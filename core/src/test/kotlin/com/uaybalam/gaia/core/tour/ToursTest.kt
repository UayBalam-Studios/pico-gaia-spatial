package com.uaybalam.gaia.core.tour

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ToursTest {
    private fun garden(id: String) = Tours.GARDEN.single { it.id == id }

    @Test
    fun `each card shows at most one how-to line`() {
        // The controls cards teach pointing and pulling the trigger once; repeating it on every card read as noise to the tester.
        (Tours.WINDOW + Tours.GARDEN).forEach { step -> assertTrue(step.id, step.controls.size <= 1) }
    }

    @Test
    fun `the garden teaches the controller buttons`() {
        val select = Tours.GARDEN.indexOfFirst { it.id == "g_select" }
        assertEquals("g_buttons", Tours.GARDEN[select + 1].id)
        assertTrue(ControlKind.BUTTONS in garden("g_select").controls)
    }

    @Test
    fun `setting up the site has no from-where-you-stand buttons`() {
        // "Here, at my feet" is gone from the marker steps: the trigger, or a pinch beside the spot.
        assertFalse(ControlKind.FEET in garden("g_align").controls)
        assertFalse(ControlKind.FEET in garden("g_site").controls)
    }
}
