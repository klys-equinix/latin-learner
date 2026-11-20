package com.example.latinlearner.fsrs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

class SchedulerEdgeCaseTest {
    private val now = 1_700_000_000_000L
    private val fsrs = Fsrs()

    private fun reviewCard(memory: MemoryState, elapsedDays: Double, state: CardState = CardState.REVIEW) = SchedCard(
        state = state,
        memory = memory,
        stepIndex = 0,
        due = now,
        lastReview = now - (elapsedDays * DAY_MS).toLong(),
        reps = 3,
        lapses = 0,
    )

    // --- Golden due dates: good_steady sequence from tools/fsrs7_ref.py, rounded to whole days ---

    @Test
    fun goldenDueDatesForGoodSteadySequence() {
        // (memory after previous step, elapsed days, expected whole-day interval from reference)
        val cases = listOf(
            Triple(MemoryState(3.9221, 3.53072398128, 3.13768), 1.0, 18L),
            Triple(MemoryState(8.21439397962, 3.4977167432, 135.769957849), 3.0, 38L),
            Triple(MemoryState(14.4098847193, 3.46503957751, 373.490413051), 7.0, 73L),
            Triple(MemoryState(24.6743123798, 3.43268918347, 687.821290127), 14.0, 134L),
            Triple(MemoryState(41.6260465696, 3.40066229338, 1082.75592271), 30.0, 248L),
        )
        val scheduler = Scheduler()
        for ((prior, elapsed, days) in cases) {
            val next = scheduler.review(reviewCard(prior, elapsed), Grade.GOOD, now, fuzz = false)
            assertEquals(CardState.REVIEW, next.state)
            assertEquals("interval for elapsed=$elapsed", days * DAY_MS, next.due - now)
        }
    }

    // --- Fuzz ---

    @Test
    fun fuzzStaysWithinFivePercentAndNeverBelowOneDay() {
        val memory = MemoryState(10.0, 5.0, 8.0)
        val raw = fsrs.intervalDays(fsrs.nextMemory(memory, 5.0, 3), 0.9)
        val exact = Scheduler().review(reviewCard(memory, 5.0), Grade.GOOD, now, fuzz = false).due - now
        val exactDays = exact / DAY_MS.toDouble()
        assertTrue("raw interval should be long enough to fuzz", raw >= 2.5)

        val seen = HashSet<Long>()
        for (seed in 0 until 300) {
            val scheduler = Scheduler(random = Random(seed))
            val days = (scheduler.review(reviewCard(memory, 5.0), Grade.GOOD, now).due - now) / DAY_MS.toDouble()
            assertTrue("fuzzed $days outside ±5% of $exactDays", abs(days - exactDays) <= exactDays * 0.05 + 1.0)
            assertTrue(days >= 1.0)
            seen.add(days.toLong())
        }
        assertTrue("fuzz should produce more than one value", seen.size > 1)
    }

    @Test
    fun shortIntervalsAreNotFuzzed() {
        val tiny = MemoryState(0.1, 6.0, 0.08)
        val a = Scheduler(random = Random(1)).review(reviewCard(tiny, 0.0), Grade.GOOD, now)
        val b = Scheduler(random = Random(2)).review(reviewCard(tiny, 0.0), Grade.GOOD, now)
        assertEquals(a.due, b.due)
    }

    // --- Same-day and boundary behaviour ---

    @Test
    fun sameDayGoodKeepsStabilityNearlyUnchanged() {
        val m = MemoryState(10.0, 5.0, 8.0)
        val after = fsrs.nextMemory(m, elapsedDays = 0.0, grade = 3)
        assertTrue(abs(after.stability - m.stability) / m.stability < 1e-3)
    }

    @Test
    fun desiredRetentionOneGivesOneDayInterval() {
        // Reference: intervalDays returns 0 at retention >= 0.9999; scheduler clamps to 1 day.
        val scheduler = Scheduler(desiredRetention = 1.0)
        val c = scheduler.review(reviewCard(MemoryState(10.0, 5.0, 8.0), 5.0), Grade.GOOD, now, fuzz = false)
        assertEquals(DAY_MS, c.due - now)
    }

    @Test
    fun veryLongIntervalIsCappedAtMaximum() {
        val huge = MemoryState(stability = 1_000_000.0, difficulty = 1.0, stabilityFast = 1_000_000.0)
        val c = Scheduler().review(reviewCard(huge, 1.0), Grade.EASY, now, fuzz = false)
        assertTrue((c.due - now) <= 36500L * DAY_MS)
        assertTrue(c.memory.stability <= 36500.0)
    }

    @Test
    fun stabilityNeverExceedsBounds() {
        var m = MemoryState.EMPTY
        repeat(100) { m = fsrs.nextMemory(m, elapsedDays = 400.0, grade = 4) }
        assertTrue(m.stability in 0.0001..36500.0)
        assertTrue(m.stabilityFast in 0.0001..36500.0)
    }

    // --- Learning and relearning transitions ---

    @Test
    fun hardOnLastLearningStepRepeatsThatStep() {
        val second = Scheduler().review(SchedCard.newCard(now), Grade.GOOD, now, fuzz = false)
        assertEquals(1, second.stepIndex)
        val repeated = Scheduler().review(second, Grade.HARD, second.due, fuzz = false)
        assertEquals(CardState.LEARNING, repeated.state)
        assertEquals(1, repeated.stepIndex)
        assertEquals(second.due + 10 * MINUTE_MS, repeated.due)
    }

    @Test
    fun goodOnRelearningStepGraduatesBackToReview() {
        val relearning = SchedCard(
            state = CardState.RELEARNING,
            memory = MemoryState(2.0, 7.0, 1.5),
            stepIndex = 0,
            due = now,
            lastReview = now - DAY_MS,
            reps = 4,
            lapses = 1,
        )
        val c = Scheduler().review(relearning, Grade.GOOD, now, fuzz = false)
        assertEquals(CardState.REVIEW, c.state)
        assertTrue(c.due - now >= DAY_MS)
        assertEquals(1, c.lapses)
    }

    @Test
    fun lapseIncrementsOnceEvenAfterRepeatedAgain() {
        var c = Scheduler().review(reviewCard(MemoryState(10.0, 5.0, 8.0), 5.0), Grade.AGAIN, now, fuzz = false)
        assertEquals(1, c.lapses)
        c = Scheduler().review(c, Grade.AGAIN, now + MINUTE_MS, fuzz = false)
        assertEquals(CardState.RELEARNING, c.state)
        assertEquals(1, c.lapses)
    }

    @Test
    fun againChangesStabilityAndDueDiffers() {
        val easy = Scheduler().review(reviewCard(MemoryState(10.0, 5.0, 8.0), 5.0), Grade.EASY, now, fuzz = false)
        val again = Scheduler().review(reviewCard(MemoryState(10.0, 5.0, 8.0), 5.0), Grade.AGAIN, now, fuzz = false)
        assertNotEquals(easy.due, again.due)
        assertTrue(again.memory.stability < easy.memory.stability)
    }
}
