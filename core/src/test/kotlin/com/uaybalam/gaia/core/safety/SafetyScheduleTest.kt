package com.uaybalam.gaia.core.safety

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SafetyScheduleTest {
    private val today = LocalDate.of(2026, 10, 30)

    @Test
    fun dailyIsDueWhenTheLastDayIsNotToday() {
        assertTrue(SafetySchedule.checklistDue(ChecklistMode.DAILY, null, today))
        assertTrue(SafetySchedule.checklistDue(ChecklistMode.DAILY, today.minusDays(1), today))
    }

    @Test
    fun dailyIsNotDueAfterAcceptingToday() {
        assertFalse(SafetySchedule.checklistDue(ChecklistMode.DAILY, today, today))
    }

    @Test
    fun everyIsAlwaysDue() {
        assertTrue(SafetySchedule.checklistDue(ChecklistMode.EVERY, today, today))
    }

    @Test
    fun theBreakReminderFiresAtTwentyAndForty() {
        assertEquals(0, SafetySchedule.breaksDue(minutes(20) - 1, 20))
        assertEquals(1, SafetySchedule.breaksDue(minutes(20), 20))
        assertEquals(1, SafetySchedule.breaksDue(minutes(40) - 1, 20))
        assertEquals(2, SafetySchedule.breaksDue(minutes(40), 20))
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
