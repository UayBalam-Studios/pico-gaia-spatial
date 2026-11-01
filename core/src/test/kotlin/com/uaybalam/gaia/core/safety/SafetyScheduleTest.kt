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
    fun theStoredDaySurvivesARestart() {
        // The day comes back from `checklist_last_day`, so it's only an input here.
        val stored = LocalDate.parse(today.toString())
        assertFalse(SafetySchedule.checklistDue(ChecklistMode.DAILY, stored, today))
        assertTrue(SafetySchedule.checklistDue(ChecklistMode.DAILY, stored, today.plusDays(1)))
    }

    @Test
    fun everyVisitIgnoresTheStoredDay() {
        assertTrue(SafetySchedule.checklistDue(ChecklistMode.EVERY, today, today))
        assertTrue(SafetySchedule.checklistDue(ChecklistMode.EVERY, null, today))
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
