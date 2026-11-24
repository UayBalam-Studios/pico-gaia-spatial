package com.uaybalam.gaia.core.tour

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ToursTest {
    private fun garden(id: String) = Tours.GARDEN.single { it.id == id }

    @Test
    fun `each card shows at most one how-to line`() {
        // The controls cards teach tapping once; repeating it on every card read as noise to the tester.
        (Tours.WINDOW + Tours.GARDEN).forEach { step -> assertTrue(step.id, step.controls.size <= 1) }
    }

    @Test
    fun `both tours teach every input on their second card`() {
        assertEquals(TourLayout.CONTROLS, Tours.WINDOW[1].layout)
        assertEquals(TourLayout.CONTROLS, Tours.GARDEN[1].layout)
    }

    @Test
    fun `dragging is taught where it moves things, for any input`() {
        assertEquals(listOf(ControlKind.DRAG), garden("g_select").controls)
        assertEquals(listOf(ControlKind.DRAG), Tours.WINDOW.single { it.id == "w_preview" }.controls)
    }

    @Test
    fun `the controller's buttons are shortcuts, after Select`() {
        val select = Tours.GARDEN.indexOfFirst { it.id == "g_select" }
        assertEquals("g_buttons", Tours.GARDEN[select + 1].id)
    }

    @Test
    fun `setting up the site has no from-where-you-stand buttons`() {
        // "Here, at my feet" is gone from the marker steps: a tap reaches the spot from where the user stands.
        assertFalse(ControlKind.FEET in garden("g_align").controls)
        assertFalse(ControlKind.FEET in garden("g_site").controls)
    }
}
