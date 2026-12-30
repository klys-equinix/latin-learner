package com.example.latinlearner.data.wordbase

import java.util.Calendar
import kotlin.math.max

const val DEFAULT_WEEKLY_GOAL = 100
const val MIN_WEEKLY_GOAL = 50

/** Keeps a weekly goal at or above [MIN_WEEKLY_GOAL]. */
fun clampWeeklyGoal(value: Int): Int = value.coerceAtLeast(MIN_WEEKLY_GOAL)

/**
 * Next week's goal: the previous goal moved halfway toward last week's read count,
 * never dropping below [MIN_WEEKLY_GOAL]. E.g. goal 50 with 80 verses read gives 65.
 */
fun nextWeeklyGoal(previousGoal: Int, weekCount: Int): Int =
    max(MIN_WEEKLY_GOAL, previousGoal + (weekCount - previousGoal) / 2)

/** Start-of-day timestamp of the first Sunday strictly after [timestamp]. */
fun nextSundayAfter(timestamp: Long): Long {
    val day = Calendar.getInstance().apply {
        timeInMillis = timestamp
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    while (day.get(Calendar.DAY_OF_WEEK) != Calendar.SUNDAY || day.timeInMillis <= timestamp) {
        day.add(Calendar.DAY_OF_YEAR, 1)
    }
    return day.timeInMillis
}

/** Whether a Sunday start-of-day lies in (storedAt, now]. */
fun sundayHasPassed(storedAt: Long, now: Long): Boolean =
    nextSundayAfter(storedAt) <= now

/** Start-of-day timestamp of the most recent Sunday at or before [timestamp]. */
fun lastSundayAtOrBefore(timestamp: Long): Long {
    val day = Calendar.getInstance().apply {
        timeInMillis = timestamp
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    while (day.get(Calendar.DAY_OF_WEEK) != Calendar.SUNDAY) {
        day.add(Calendar.DAY_OF_YEAR, -1)
    }
    return day.timeInMillis
}

/** Whether more than one Sunday start-of-day lies in (storedAt, now]. */
fun moreThanOneSundayElapsed(storedAt: Long, now: Long): Boolean {
    if (!sundayHasPassed(storedAt, now)) return false
    return nextSundayAfter(storedAt) < lastSundayAtOrBefore(now)
}

/**
 * Recalculates the goal after a Sunday has passed since it was stored.
 * One elapsed Sunday moves the goal halfway toward that week's read count; if more
 * than one Sunday has elapsed, the goal resets to [DEFAULT_WEEKLY_GOAL] and the week
 * restarts from now. An overridden goal is left untouched.
 * [readTimes] are read timestamps since [WeeklyGoalEntity.storedAt].
 */
fun recalculateWeeklyGoal(goal: WeeklyGoalEntity, readTimes: List<Long>, now: Long): WeeklyGoalEntity {
    if (goal.overridden || !sundayHasPassed(goal.storedAt, now)) return goal
    if (moreThanOneSundayElapsed(goal.storedAt, now)) {
        return goal.copy(storedAt = now, verseCount = DEFAULT_WEEKLY_GOAL)
    }
    val weekEnd = nextSundayAfter(goal.storedAt)
    val count = readTimes.count { it >= goal.storedAt && it < weekEnd }
    return goal.copy(storedAt = weekEnd, verseCount = nextWeeklyGoal(goal.verseCount, count))
}

/** Verses read since the current goal week started, against the goal. */
data class WeeklyProgress(val readCount: Int, val goal: Int) {
    /** Share of the goal reached, in 0..1; 0 when the goal is not positive. */
    fun fraction(): Float =
        if (goal <= 0) 0f else (readCount.toFloat() / goal).coerceIn(0f, 1f)
}
