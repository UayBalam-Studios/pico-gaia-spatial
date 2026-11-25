package com.uaybalam.gaia.core.safety

import org.junit.Assert.assertEquals
import org.junit.Test

class SafetyScheduleTest {
    @Test
    fun theBreakReminderFiresAtTwentyAndForty() {
        assertEquals(0, SafetySchedule.breaksDue(minutes(20) - 1, 20))
        assertEquals(1, SafetySchedule.breaksDue(minutes(20), 20))
        assertEquals(1, SafetySchedule.breaksDue(minutes(40) - 1, 20))
        assertEquals(2, SafetySchedule.breaksDue(minutes(40), 20))
    }

    @Test
    fun aFifteenMinuteBreakRemindsAtFifteenAndThirty() {
        assertEquals(0, SafetySchedule.breaksDue(minutes(15) - 1, 15))
        assertEquals(1, SafetySchedule.breaksDue(minutes(15), 15))
        assertEquals(1, SafetySchedule.breaksDue(minutes(30) - 1, 15))
        assertEquals(2, SafetySchedule.breaksDue(minutes(30), 15))
    }

    @Test
    fun breakRemindersCanBeOff() {
        assertEquals(0, SafetySchedule.breaksDue(minutes(90), 0))
    }

    @Test
    fun theCountRestartsWhenTheStageReopens() {
        assertEquals(2, SafetySchedule.breaksDue(minutes(45), 20))
        // A reopened Stage counts from its own open time.
        assertEquals(0, SafetySchedule.breaksDue(minutes(5), 20))
    }

    @Test
    fun zeroMeansOff() {
        assertEquals(0, SafetySchedule.breaksDue(minutes(120), 0))
    }

    private fun minutes(n: Long) = n * 60_000L
}
