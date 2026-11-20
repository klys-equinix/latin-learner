package com.example.latinlearner.fsrs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SchedulerTest {
    private val scheduler = Scheduler()
    private val now = 1_000_000_000_000L

    private fun reviewCard(lastReviewDaysAgo: Long) = SchedCard(
        state = CardState.REVIEW,
        memory = MemoryState(stability = 10.0, difficulty = 5.0, stabilityFast = 8.0),
        stepIndex = 0,
        due = now,
        lastReview = now - lastReviewDaysAgo * DAY_MS,
        reps = 5,
        lapses = 0,
    )

    @Test
    fun newCardAgainGoesToFirstStepInOneMinute() {
        val c = scheduler.review(SchedCard.newCard(now), Grade.AGAIN, now, fuzz = false)
        assertEquals(CardState.LEARNING, c.state)
        assertEquals(0, c.stepIndex)
        assertEquals(now + MINUTE_MS, c.due)
    }

    @Test
    fun newCardGoodMovesToSecondStepTenMinutes() {
        val c = scheduler.review(SchedCard.newCard(now), Grade.GOOD, now, fuzz = false)
        assertEquals(CardState.LEARNING, c.state)
        assertEquals(1, c.stepIndex)
        assertEquals(now + 10 * MINUTE_MS, c.due)
    }

    @Test
    fun goodOnLastStepGraduatesToReviewOfAtLeastOneDay() {
        val second = scheduler.review(SchedCard.newCard(now), Grade.GOOD, now, fuzz = false)
        val graduated = scheduler.review(second, Grade.GOOD, second.due, fuzz = false)
        assertEquals(CardState.REVIEW, graduated.state)
        assertTrue(graduated.due - second.due >= DAY_MS)
    }

    @Test
    fun easyOnNewCardGraduatesImmediately() {
        val c = scheduler.review(SchedCard.newCard(now), Grade.EASY, now, fuzz = false)
        assertEquals(CardState.REVIEW, c.state)
        assertTrue(c.due - now >= DAY_MS)
    }

    @Test
    fun againOnReviewCardLapsesIntoRelearning() {
        val c = scheduler.review(reviewCard(5), Grade.AGAIN, now, fuzz = false)
        assertEquals(CardState.RELEARNING, c.state)
        assertEquals(1, c.lapses)
        assertEquals(now + 10 * MINUTE_MS, c.due)
    }

    @Test
    fun previewOrdersDelaysByGrade() {
        val delays = scheduler.previewDelays(reviewCard(5), now)
        assertTrue(delays.getValue(Grade.AGAIN) < delays.getValue(Grade.HARD))
        assertTrue(delays.getValue(Grade.HARD) <= delays.getValue(Grade.GOOD))
        assertTrue(delays.getValue(Grade.GOOD) <= delays.getValue(Grade.EASY))
    }

    @Test
    fun reviewsAreCountedAsReps() {
        val c = scheduler.review(SchedCard.newCard(now), Grade.GOOD, now, fuzz = false)
        assertEquals(1, c.reps)
    }
}
