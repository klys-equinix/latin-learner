package com.example.latinlearner.data.wordbase

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

class WeeklyGoalTest {

    /** Local-noon timestamp; the day of week of a local date is timezone-independent. */
    private fun day(year: Int, month: Int, dayOfMonth: Int, hour: Int = 12): Long =
        Calendar.getInstance().apply {
            set(year, month - 1, dayOfMonth, hour, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private fun startOfDay(timestamp: Long): Long =
        Calendar.getInstance().apply {
            timeInMillis = timestamp
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    // 2025-06-02 is a Monday; 2025-06-08 and 2025-06-15 are Sundays.
    private val monday = day(2025, 6, 2)
    private val sunday = day(2025, 6, 8)
    private val nextSunday = day(2025, 6, 15)

    @Test
    fun nextGoalMovesHalfwayTowardWeekCount() {
        assertEquals(65, nextWeeklyGoal(50, 80))
        assertEquals(50, nextWeeklyGoal(50, 50))
        assertEquals(53, nextWeeklyGoal(65, 40))
        assertEquals(60, nextWeeklyGoal(100, 20))
        // Odd differences truncate toward zero.
        assertEquals(65, nextWeeklyGoal(50, 81))
    }

    @Test
    fun nextGoalNeverDropsBelowMinimum() {
        assertEquals(MIN_WEEKLY_GOAL, nextWeeklyGoal(60, 0))
        assertEquals(MIN_WEEKLY_GOAL, nextWeeklyGoal(50, 0))
        assertEquals(MIN_WEEKLY_GOAL, nextWeeklyGoal(50, 10))
    }

    @Test
    fun clampKeepsGoalAtOrAboveMinimum() {
        assertEquals(MIN_WEEKLY_GOAL, clampWeeklyGoal(0))
        assertEquals(MIN_WEEKLY_GOAL, clampWeeklyGoal(30))
        assertEquals(80, clampWeeklyGoal(80))
    }

    @Test
    fun noSundayPassedWithinSameWeek() {
        assertEquals(false, sundayHasPassed(monday, day(2025, 6, 7)))
        assertEquals(false, sundayHasPassed(monday, monday))
        assertEquals(false, sundayHasPassed(sunday, monday))
    }

    @Test
    fun sundayAfterStoredAtHasPassed() {
        assertEquals(true, sundayHasPassed(monday, day(2025, 6, 9)))
        assertEquals(startOfDay(sunday), nextSundayAfter(monday))
    }

    @Test
    fun sundayAtExactlyNowCountsAsPassed() {
        assertEquals(true, sundayHasPassed(monday, startOfDay(sunday)))
    }

    @Test
    fun sundayAtExactlyStoredAtDoesNotCount() {
        assertEquals(false, sundayHasPassed(startOfDay(sunday), day(2025, 6, 9)))
        assertEquals(startOfDay(nextSunday), nextSundayAfter(startOfDay(sunday)))
    }

    @Test
    fun lastSundayAtOrBeforeFindsMostRecentSunday() {
        assertEquals(startOfDay(sunday), lastSundayAtOrBefore(day(2025, 6, 9)))
        assertEquals(startOfDay(sunday), lastSundayAtOrBefore(startOfDay(sunday)))
        // 2025-06-01 is the Sunday immediately before the Monday 2025-06-02.
        assertEquals(startOfDay(day(2025, 6, 1)), lastSundayAtOrBefore(monday))
    }

    @Test
    fun recalculationWithoutSundayLeavesGoalUntouched() {
        val goal = WeeklyGoalEntity(id = 1, storedAt = monday, verseCount = 50, overridden = false)
        assertEquals(goal, recalculateWeeklyGoal(goal, listOf(day(2025, 6, 3)), day(2025, 6, 7)))
    }

    @Test
    fun overriddenGoalIsNeverRecalculated() {
        val goal = WeeklyGoalEntity(id = 1, storedAt = monday, verseCount = 120, overridden = true)
        assertEquals(goal, recalculateWeeklyGoal(goal, List(200) { monday + it }, day(2025, 6, 16)))
    }

    @Test
    fun recalculationMovesGoalHalfwayAndRestartsWeekOnSunday() {
        val goal = WeeklyGoalEntity(id = 1, storedAt = monday, verseCount = 50, overridden = false)
        val readTimes = List(80) { day(2025, 6, 4, hour = 10) + it * 1000L }
        val result = recalculateWeeklyGoal(goal, readTimes, day(2025, 6, 9))
        assertEquals(65, result.verseCount)
        assertEquals(startOfDay(sunday), result.storedAt)
    }

    @Test
    fun readsAfterSundayCountTowardTheNewWeek() {
        val goal = WeeklyGoalEntity(id = 1, storedAt = monday, verseCount = 50, overridden = false)
        val readTimes = List(80) { day(2025, 6, 4, hour = 10) + it * 1000L } +
            List(10) { day(2025, 6, 9, hour = 10) + it * 1000L }
        val result = recalculateWeeklyGoal(goal, readTimes, day(2025, 6, 10))
        assertEquals(65, result.verseCount)
        assertEquals(startOfDay(sunday), result.storedAt)
    }

    @Test
    fun moreThanOneSundayElapsedOnlyWithTwoSundays() {
        // No Sunday, one Sunday, two Sundays in (storedAt, now].
        assertEquals(false, moreThanOneSundayElapsed(monday, day(2025, 6, 7)))
        assertEquals(false, moreThanOneSundayElapsed(monday, day(2025, 6, 9)))
        assertEquals(true, moreThanOneSundayElapsed(monday, day(2025, 6, 16)))
        // A Sunday exactly at storedAt does not count; one exactly at now does.
        assertEquals(false, moreThanOneSundayElapsed(startOfDay(sunday), startOfDay(nextSunday)))
        assertEquals(true, moreThanOneSundayElapsed(monday, startOfDay(nextSunday)))
    }

    @Test
    fun moreThanOneSundayElapsedResetsGoalToDefault() {
        val goal = WeeklyGoalEntity(id = 1, storedAt = monday, verseCount = 50, overridden = false)
        val readTimes = List(80) { day(2025, 6, 4, hour = 10) + it * 1000L } +
            List(65) { day(2025, 6, 10, hour = 10) + it * 1000L }
        val result = recalculateWeeklyGoal(goal, readTimes, day(2025, 6, 16))
        // Two Sundays elapsed: the goal resets to the default and the week restarts now.
        assertEquals(DEFAULT_WEEKLY_GOAL, result.verseCount)
        assertEquals(day(2025, 6, 16), result.storedAt)
    }

    @Test
    fun recalculationReducesGoalWhenWeekFallsShort() {
        val goal = WeeklyGoalEntity(id = 1, storedAt = monday, verseCount = 100, overridden = false)
        val readTimes = List(20) { day(2025, 6, 4, hour = 10) + it * 1000L }
        val result = recalculateWeeklyGoal(goal, readTimes, day(2025, 6, 9))
        // 100 + (20 - 100) / 2 = 60: reduced, but still above the 50 floor.
        assertEquals(60, result.verseCount)
        assertEquals(startOfDay(sunday), result.storedAt)
    }

    @Test
    fun missedWeekDropsGoalButNotBelowMinimum() {
        val goal = WeeklyGoalEntity(id = 1, storedAt = monday, verseCount = 60, overridden = false)
        // One week, nothing read: 60 + (0 - 60) / 2 = 30, floored to 50.
        val result = recalculateWeeklyGoal(goal, emptyList(), day(2025, 6, 9))
        assertEquals(MIN_WEEKLY_GOAL, result.verseCount)
        assertEquals(startOfDay(sunday), result.storedAt)
    }

    @Test
    fun progressFractionIsClamped() {
        assertEquals(0f, WeeklyProgress(0, 50).fraction(), 0.0001f)
        assertEquals(0.5f, WeeklyProgress(25, 50).fraction(), 0.0001f)
        assertEquals(1f, WeeklyProgress(80, 50).fraction(), 0.0001f)
        assertEquals(0f, WeeklyProgress(10, 0).fraction(), 0.0001f)
    }
}
