package com.uaybalam.gaia.core.tour

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ToursTest {
    private fun garden(id: String) = Tours.GARDEN.single { it.id == id }

    private val hands = setOf(ControlKind.PINCH, ControlKind.DRAG)
    private val controller = setOf(ControlKind.TRIGGER, ControlKind.TRIGGER_DRAG)

    @Test
    fun `each card shows at most one how-to line per input`() {
        // Repeating a line on every card read as noise to the tester; one for hands and one for a controller is the most.
        (Tours.WINDOW + Tours.GARDEN).forEach { step ->
            assertTrue(step.id, step.controls.count { it in hands } <= 1)
            assertTrue(step.id, step.controls.count { it in controller } <= 1)
        }
    }

    @Test
    fun `every hand tip comes with the controller's, after it`() {
        // The human (2026-11-24): the pinch tips had left the controller's out.
        (Tours.WINDOW + Tours.GARDEN).forEach { step ->
            val c = step.controls
            if (ControlKind.PINCH in c) assertEquals(step.id, c.indexOf(ControlKind.PINCH) + 1, c.indexOf(ControlKind.TRIGGER))
            if (ControlKind.DRAG in c) assertEquals(step.id, c.indexOf(ControlKind.DRAG) + 1, c.indexOf(ControlKind.TRIGGER_DRAG))
            if (ControlKind.TRIGGER in c) assertTrue(step.id, ControlKind.PINCH in c)
            if (ControlKind.TRIGGER_DRAG in c) assertTrue(step.id, ControlKind.DRAG in c)
        }
    }

    @Test
    fun `both tours teach every input on their second card`() {
        assertEquals(TourLayout.CONTROLS, Tours.WINDOW[1].layout)
        assertEquals(TourLayout.CONTROLS, Tours.GARDEN[1].layout)
    }

    @Test
    fun `the welcome cards say how to press a button with a pinch`() {
        assertEquals(listOf(ControlKind.PINCH, ControlKind.TRIGGER), Tours.WINDOW.first().controls)
        assertEquals(listOf(ControlKind.PINCH, ControlKind.TRIGGER), Tours.GARDEN.first().controls)
    }

    @Test
    fun `the window tour lets the user practice a pinch and a drag right after the controls card`() {
        assertEquals(listOf("w_controls", "w_pinch", "w_drag", "w_plan"), Tours.WINDOW.subList(1, 5).map { it.id })
        val pinch = Tours.WINDOW[2]
        val drag = Tours.WINDOW[3]
        assertEquals(TourPractice.TAP, pinch.practice)
        assertEquals(TourSignal.PRACTICE_TAP, pinch.await)
        assertEquals(listOf(ControlKind.PINCH, ControlKind.TRIGGER), pinch.controls)
        assertEquals(TourPractice.DRAG, drag.practice)
        assertEquals(TourSignal.PRACTICE_DRAG, drag.await)
        assertEquals(listOf(ControlKind.DRAG, ControlKind.TRIGGER_DRAG), drag.controls)
        // Practiced on the card itself, so they need nothing on screen and apply everywhere.
        assertTrue(pinch.requires.isEmpty() && drag.requires.isEmpty() && pinch.target == null && drag.target == null)
    }

    @Test
    fun `every practice step waits for its own practice`() {
        (Tours.WINDOW + Tours.GARDEN).filter { it.practice != null }.forEach { step -> assertEquals(step.id, step.practice!!.signal, step.await) }
    }

    @Test
    fun `dragging is taught where it moves things, for any input`() {
        val drags = listOf(ControlKind.DRAG, ControlKind.TRIGGER_DRAG)
        assertEquals(drags, garden("g_select").controls)
        assertEquals(drags, Tours.WINDOW.single { it.id == "w_preview" }.controls)
        assertEquals(drags, Tours.WINDOW.single { it.id == "w_volume" }.controls)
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

    @Test
    fun `the step card waits for the garden tour's set-up card`() {
        val setup = Tours.GARDEN.indexOfFirst { it.id == Tours.GARDEN_SETUP_STEP }
        assertTrue(setup > 0)
        assertTrue(Tours.stepCardAllowed(null))
        assertTrue(Tours.stepCardAllowed(TourState(TourId.WINDOW, 0)))
        assertFalse(Tours.stepCardAllowed(TourState(TourId.GARDEN, 0)))
        assertFalse(Tours.stepCardAllowed(TourState(TourId.GARDEN, setup - 1)))
        assertTrue(Tours.stepCardAllowed(TourState(TourId.GARDEN, setup)))
        assertTrue(Tours.stepCardAllowed(TourState(TourId.GARDEN, setup + 1)))
    }
}
