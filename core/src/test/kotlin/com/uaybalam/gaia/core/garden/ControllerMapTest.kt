package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.config.ControllerConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ControllerMapTest {
    private val map = ControllerMap()

    private fun frame(
        a: Boolean = false,
        b: Boolean = false,
        x: Boolean = false,
        y: Boolean = false,
        trigger: Boolean = false,
        grip: Boolean = false,
        sx: Double = 0.0,
        sy: Double = 0.0,
        now: Long = 0L,
        leftStick: Boolean = false,
        rightStick: Boolean = false,
    ) = map.update(a, b, x, y, trigger, grip, sx, sy, now, leftStick, rightStick)

    @Test
    fun `pressing the sticks hides the plan and calls the dock, once per press, with any modifier`() {
        assertEquals(listOf(PadCommand.HIDE_PLAN), frame(leftStick = true))
        assertTrue(frame(leftStick = true).isEmpty())
        frame()
        assertEquals(listOf(PadCommand.CALL_DOCK), frame(rightStick = true, trigger = true))
        assertTrue(frame(rightStick = true).isEmpty())
        frame()
        assertEquals(listOf(PadCommand.HIDE_PLAN, PadCommand.CALL_DOCK), frame(leftStick = true, rightStick = true, grip = true))
    }

    @Test
    fun `a stick pressed while pushed over still nudges`() {
        assertEquals(listOf(PadCommand.CALL_DOCK, PadCommand.NUDGE_RIGHT), frame(rightStick = true, sx = 1.0))
    }

    @Test
    fun `reset forgets a held stick, as it does the buttons`() {
        frame(leftStick = true)
        map.reset()
        assertEquals(listOf(PadCommand.HIDE_PLAN), frame(leftStick = true))
    }

    /** Presses one button with the modifiers given, then lets everything go. */
    private fun press(button: Char, trigger: Boolean = false, grip: Boolean = false): List<PadCommand> {
        val result = frame(a = button == 'A', b = button == 'B', x = button == 'X', y = button == 'Y', trigger = trigger, grip = grip)
        frame()
        return result
    }

    @Test
    fun `each button acts once per press`() {
        assertEquals(listOf(PadCommand.PRIMARY), frame(a = true))
        assertTrue(frame(a = true).isEmpty())
        assertTrue(frame().isEmpty())
        assertEquals(listOf(PadCommand.PRIMARY), frame(a = true))
    }

    @Test
    fun `alone, A moves, B cancels, X and Y turn 15 degrees`() {
        assertEquals(listOf(PadCommand.PRIMARY), press('A'))
        assertEquals(listOf(PadCommand.CANCEL), press('B'))
        assertEquals(listOf(PadCommand.TURN_LEFT), press('X'))
        assertEquals(listOf(PadCommand.TURN_RIGHT), press('Y'))
    }

    @Test
    fun `with the left trigger, A duplicates, B deletes, X undoes and Y redoes`() {
        assertEquals(listOf(PadCommand.DUPLICATE), press('A', trigger = true))
        assertEquals(listOf(PadCommand.DELETE), press('B', trigger = true))
        assertEquals(listOf(PadCommand.UNDO), press('X', trigger = true))
        assertEquals(listOf(PadCommand.REDO), press('Y', trigger = true))
    }

    @Test
    fun `with the left grip, A raises, B lowers, X turns 90 degrees and Y brings it here`() {
        assertEquals(listOf(PadCommand.RAISE), press('A', grip = true))
        assertEquals(listOf(PadCommand.LOWER), press('B', grip = true))
        assertEquals(listOf(PadCommand.TURN_QUARTER), press('X', grip = true))
        assertEquals(listOf(PadCommand.BRING_HERE), press('Y', grip = true))
    }

    @Test
    fun `the trigger wins when both modifiers are held`() {
        assertEquals(listOf(PadCommand.UNDO), press('X', trigger = true, grip = true))
    }

    @Test
    fun `the stick nudges along its main axis`() {
        assertEquals(listOf(PadCommand.NUDGE_LEFT), frame(sx = -0.9, sy = 0.2))
        frame()
        assertEquals(listOf(PadCommand.NUDGE_RIGHT), frame(sx = 0.8))
        frame()
        assertEquals(listOf(PadCommand.NUDGE_FORWARD), frame(sy = 0.9))
        frame()
        assertEquals(listOf(PadCommand.NUDGE_BACK), frame(sy = -0.7, sx = 0.1))
    }

    @Test
    fun `a held stick repeats after a pause, and lets go below the off line`() {
        assertEquals(listOf(PadCommand.NUDGE_RIGHT), frame(sx = 0.9, now = 0))
        assertTrue(frame(sx = 0.9, now = ControllerConfig.REPEAT_DELAY_MS - 1).isEmpty())
        assertEquals(listOf(PadCommand.NUDGE_RIGHT), frame(sx = 0.9, now = ControllerConfig.REPEAT_DELAY_MS))
        assertTrue(frame(sx = 0.9, now = ControllerConfig.REPEAT_DELAY_MS + 100).isEmpty())
        assertEquals(listOf(PadCommand.NUDGE_RIGHT), frame(sx = 0.9, now = ControllerConfig.REPEAT_DELAY_MS + ControllerConfig.REPEAT_MS))
        assertTrue(frame(sx = 0.1, now = 2010).isEmpty())
        assertEquals(listOf(PadCommand.NUDGE_RIGHT), frame(sx = 0.9, now = 2020))
    }

    @Test
    fun `a small push does nothing`() {
        assertTrue(frame(sx = 0.5, sy = -0.4).isEmpty())
    }

    @Test
    fun `a button held when the garden opens isn't a press`() {
        map.reset(a = true)
        assertTrue(frame(a = true).isEmpty())
    }
}
