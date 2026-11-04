package com.uaybalam.gaia.core.volume

import com.uaybalam.gaia.core.volume.VolumeCommand.Close
import com.uaybalam.gaia.core.volume.VolumeCommand.Minimize
import com.uaybalam.gaia.core.volume.VolumeCommand.Open
import com.uaybalam.gaia.core.volume.VolumeCommand.Restore
import com.uaybalam.gaia.core.volume.VolumeCommand.SwitchOff
import com.uaybalam.gaia.core.volume.VolumeEvent.GardenClosed
import com.uaybalam.gaia.core.volume.VolumeEvent.GardenClosing
import com.uaybalam.gaia.core.volume.VolumeEvent.GardenOpened
import com.uaybalam.gaia.core.volume.VolumeEvent.Gone
import com.uaybalam.gaia.core.volume.VolumeEvent.Minimized
import com.uaybalam.gaia.core.volume.VolumeEvent.OpenFailed
import com.uaybalam.gaia.core.volume.VolumeEvent.PlannerGone
import com.uaybalam.gaia.core.volume.VolumeEvent.PlannerShown
import com.uaybalam.gaia.core.volume.VolumeEvent.Restored
import com.uaybalam.gaia.core.volume.VolumeEvent.Shown
import com.uaybalam.gaia.core.volume.VolumeEvent.Switch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VolumeRulesTest {
    /** Feeds [events] in order; returns the last step and every command on the way. */
    private class Run(start: VolumeState = VolumeState()) {
        var state = start
        val commands = mutableListOf<VolumeCommand>()
        val closed = mutableListOf<VolumeCloseReason>()

        fun feed(vararg events: VolumeEvent): Run {
            for (event in events) {
                val step = VolumeRules.reduce(state, event)
                state = step.state
                commands += step.commands
                step.closed?.let(closed::add)
            }
            return this
        }

        fun take(): List<VolumeCommand> = commands.toList().also { commands.clear() }
    }

    /** The switch on, PlannerWindow up and the volume shown. */
    private fun open(): Run = Run().feed(Switch(true), PlannerShown, Shown).also { it.take() }

    @Test
    fun opensOnceTheSwitchIsOnAndPlannerWindowIsUp() {
        val run = Run().feed(Switch(true))
        assertEquals(emptyList<VolumeCommand>(), run.take())
        run.feed(PlannerShown)
        assertEquals(listOf(Open), run.take())
        assertTrue(run.state.opening)
        run.feed(Shown)
        assertEquals(emptyList<VolumeCommand>(), run.take())
        assertTrue(run.state.shown)
        assertFalse(run.state.opening)
    }

    @Test
    fun aSecondEventWhileOpeningDoesNotOpenTwice() {
        val run = Run().feed(PlannerShown, Switch(true), PlannerShown)
        assertEquals(listOf(Open), run.take())
    }

    @Test
    fun theSwitchOffClosesItAndStaysOff() {
        val run = open().feed(Switch(false))
        assertEquals(listOf(Close(VolumeCloseReason.SETTING)), run.take())
        run.feed(Gone)
        assertEquals(emptyList<VolumeCommand>(), run.take())
        assertEquals(listOf(VolumeCloseReason.SETTING), run.closed)
        assertFalse(run.state.shown)
    }

    @Test
    fun theUsersCloseTurnsTheSwitchOff() {
        val run = open().feed(Gone)
        assertEquals(listOf(SwitchOff), run.take())
        assertEquals(listOf(VolumeCloseReason.USER), run.closed)
        assertFalse(run.state.switchOn)
        // The switch's own change then arrives and does nothing more.
        run.feed(Switch(false))
        assertEquals(emptyList<VolumeCommand>(), run.take())
    }

    @Test
    fun plannerWindowClosingClosesItButKeepsTheSwitch() {
        val run = open().feed(PlannerGone)
        assertEquals(listOf(Close(VolumeCloseReason.PLANNER)), run.take())
        run.feed(Gone)
        assertEquals(listOf(VolumeCloseReason.PLANNER), run.closed)
        assertTrue(run.state.switchOn)
        run.feed(PlannerShown)
        assertEquals(listOf(Open), run.take())
    }

    @Test
    fun theGardenMinimizesAndRestoresIt() {
        val run = open().feed(GardenOpened)
        assertEquals(listOf(Minimize), run.take())
        run.feed(Minimized(true))
        assertTrue(run.state.minimized)
        run.feed(GardenClosing)
        assertEquals(listOf(Restore), run.take())
        run.feed(Restored(true), GardenClosed)
        assertEquals(emptyList<VolumeCommand>(), run.take())
        assertFalse(run.state.minimized)
        assertTrue(run.closed.isEmpty())
    }

    @Test
    fun whenMinimizingFailsItClosesForTheGardenAndOpensAfter() {
        val run = open().feed(GardenOpened, Minimized(false))
        assertEquals(listOf(Minimize, Close(VolumeCloseReason.GARDEN)), run.take())
        run.feed(Gone)
        assertEquals(emptyList<VolumeCommand>(), run.take())
        assertEquals(listOf(VolumeCloseReason.GARDEN), run.closed)
        assertTrue(run.state.switchOn)
        run.feed(GardenClosing)
        assertEquals(emptyList<VolumeCommand>(), run.take())
        run.feed(GardenClosed)
        assertEquals(listOf(Open), run.take())
    }

    @Test
    fun whenRestoringFailsOpeningBringsItForwardAfterTheGarden() {
        val run = open().feed(GardenOpened, Minimized(true), GardenClosing, Restored(false))
        run.take()
        run.feed(GardenClosed)
        assertEquals(listOf(Open), run.take())
        assertFalse(run.state.minimized)
        assertFalse(run.state.opening)
    }

    @Test
    fun aVolumeGoneDuringTheGardenComesBackAfterIt() {
        val run = open().feed(GardenOpened, Minimized(true))
        run.take()
        run.feed(Gone)
        assertEquals(listOf(VolumeCloseReason.GARDEN), run.closed)
        assertEquals(emptyList<VolumeCommand>(), run.take())
        run.feed(GardenClosing)
        assertEquals(emptyList<VolumeCommand>(), run.take())
        run.feed(GardenClosed)
        assertEquals(listOf(Open), run.take())
    }

    @Test
    fun theSwitchOffDuringTheGardenClosesItAfter() {
        val run = open().feed(GardenOpened, Minimized(true), Switch(false))
        run.take()
        run.feed(GardenClosing, Restored(true))
        assertEquals(listOf(Restore), run.take())
        run.feed(GardenClosed)
        assertEquals(listOf(Close(VolumeCloseReason.SETTING)), run.take())
    }

    @Test
    fun aCloseAskedWhileOpeningIsAskedAgainOnceShown() {
        val run = Run().feed(Switch(true), PlannerShown, Switch(false))
        assertEquals(listOf(Open, Close(VolumeCloseReason.SETTING)), run.take())
        run.feed(Shown)
        assertEquals(listOf(Close(VolumeCloseReason.SETTING)), run.take())
        run.feed(Gone)
        assertEquals(listOf(VolumeCloseReason.SETTING), run.closed)
        assertEquals(emptyList<VolumeCommand>(), run.take())
    }

    @Test
    fun aFailedOpenTurnsTheSwitchOff() {
        val run = Run().feed(Switch(true), PlannerShown, OpenFailed)
        assertEquals(listOf(Open, SwitchOff), run.take())
        assertEquals(listOf(VolumeCloseReason.FAILED), run.closed)
        assertFalse(run.state.opening)
        assertFalse(run.state.switchOn)
    }

    @Test
    fun theGardenWithTheSwitchOffTouchesNothing() {
        val run = Run().feed(PlannerShown, GardenOpened, GardenClosing, GardenClosed)
        assertEquals(emptyList<VolumeCommand>(), run.take())
        assertNull(run.state.closing)
    }

    @Test
    fun turningTheSwitchOnDuringTheGardenOpensItAfter() {
        val run = Run().feed(PlannerShown, GardenOpened, Switch(true))
        assertEquals(emptyList<VolumeCommand>(), run.take())
        run.feed(GardenClosing, GardenClosed)
        assertEquals(listOf(Open), run.take())
    }
}
