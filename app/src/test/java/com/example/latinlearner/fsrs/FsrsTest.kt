package com.example.latinlearner.fsrs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FsrsTest {
    private val fsrs = Fsrs()
    private val reviewed = MemoryState(stability = 10.0, difficulty = 5.0, stabilityFast = 8.0)

    @Test
    fun firstReviewStabilityIsWeightForGrade() {
        val m = fsrs.nextMemory(MemoryState.EMPTY, elapsedDays = 0.0, grade = 3)
        assertEquals(FSRS7_DEFAULT_WEIGHTS[2], m.stability, 1e-9)
    }

    @Test
    fun difficultyDecreasesWithGrade() {
        assertTrue(fsrs.initialDifficulty(1) > fsrs.initialDifficulty(3))
        assertTrue(fsrs.initialDifficulty(3) > fsrs.initialDifficulty(4))
        assertTrue(fsrs.initialDifficulty(4) >= 1.0)
    }

    @Test
    fun retrievabilityNearOneAtZeroAndDecaysOverTime() {
        assertTrue(fsrs.retrievability(0.0, reviewed) > 0.9999)
        val r1 = fsrs.retrievability(1.0, reviewed)
        val r5 = fsrs.retrievability(5.0, reviewed)
        val r30 = fsrs.retrievability(30.0, reviewed)
        assertTrue(r1 > r5 && r5 > r30)
        assertTrue(r30 > 0.0)
    }

    @Test
    fun higherDesiredRetentionGivesShorterInterval() {
        val i80 = fsrs.intervalDays(reviewed, 0.8)
        val i90 = fsrs.intervalDays(reviewed, 0.9)
        val i95 = fsrs.intervalDays(reviewed, 0.95)
        assertTrue(i80 > i90 && i90 > i95)
    }

    @Test
    fun intervalMeetsDesiredRetention() {
        val interval = fsrs.intervalDays(reviewed, 0.9)
        assertEquals(0.9, fsrs.retrievability(interval, reviewed), 1e-3)
    }

    @Test
    fun againLowersStabilityAndGoodRaisesIt() {
        val again = fsrs.nextMemory(reviewed, elapsedDays = 5.0, grade = 1)
        val good = fsrs.nextMemory(reviewed, elapsedDays = 5.0, grade = 3)
        assertTrue(again.stability < reviewed.stability)
        assertTrue(good.stability > reviewed.stability)
    }

    @Test
    fun stabilityOrderingHardGoodEasy() {
        val hard = fsrs.nextMemory(reviewed, 5.0, 2).stability
        val good = fsrs.nextMemory(reviewed, 5.0, 3).stability
        val easy = fsrs.nextMemory(reviewed, 5.0, 4).stability
        assertTrue(hard < good)
        assertTrue(easy >= good)
    }

    @Test
    fun againRaisesDifficultyGoodDoesNot() {
        val again = fsrs.nextMemory(reviewed, 5.0, 1).difficulty
        val good = fsrs.nextMemory(reviewed, 5.0, 3).difficulty
        assertTrue(again > good)
    }

    @Test
    fun difficultyStaysWithinBounds() {
        var m = MemoryState.EMPTY
        repeat(200) { i -> m = fsrs.nextMemory(m, elapsedDays = 1.0, grade = if (i % 3 == 0) 1 else 4) }
        assertTrue(m.difficulty in 1.0..10.0)
        assertTrue(m.stability > 0.0)
    }
}
