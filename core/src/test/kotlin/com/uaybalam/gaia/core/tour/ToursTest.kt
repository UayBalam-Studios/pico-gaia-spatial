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
    fun `the welcome cards say how to press a button with a pinch`() {
        assertEquals(listOf(ControlKind.PINCH), Tours.WINDOW.first().controls)
        assertEquals(listOf(ControlKind.PINCH), Tours.GARDEN.first().controls)
    }

    @Test
    fun `the window tour lets the user practice a pinch and a drag right after the controls card`() {
        assertEquals(listOf("w_controls", "w_pinch", "w_drag", "w_plan"), Tours.WINDOW.subList(1, 5).map { it.id })
        val pinch = Tours.WINDOW[2]
        val drag = Tours.WINDOW[3]
        assertEquals(TourPractice.TAP, pinch.practice)
        assertEquals(TourSignal.PRACTICE_TAP, pinch.await)
        assertEquals(TourPractice.DRAG, drag.practice)
        assertEquals(TourSignal.PRACTICE_DRAG, drag.await)
        // Practiced on the card itself, so they need nothing on screen and apply everywhere.
        assertTrue(pinch.requires.isEmpty() && drag.requires.isEmpty() && pinch.target == null && drag.target == null)
    }

    @Test
    fun `every practice step waits for its own practice`() {
        (Tours.WINDOW + Tours.GARDEN).filter { it.practice != null }.forEach { step -> assertEquals(step.id, step.practice!!.signal, step.await) }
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
