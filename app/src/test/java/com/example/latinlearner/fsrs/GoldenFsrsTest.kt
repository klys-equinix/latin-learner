package com.example.latinlearner.fsrs

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.abs
import kotlin.math.max

/*
 * Golden values from tools/fsrs7_ref.py: an independent double-precision
 * transcription of fsrs-rs FSRS-7 (model_v7.rs, model.rs). Not the output of running
 * fsrs-rs itself, so it guards against porting errors in Fsrs/Scheduler, not against
 * upstream changes. Re-generate with `python3 -I tools/fsrs7_ref.py` when weights change.
 */
class GoldenFsrsTest {
    private val fsrs = Fsrs()

    private fun assertClose(expected: Double, actual: Double, what: String) {
        assertEquals(what, expected, actual, max(1e-9, abs(expected) * 1e-6))
    }

    private fun assertMemory(s: Double, d: Double, sf: Double, actual: MemoryState, what: String) {
        assertClose(s, actual.stability, "$what stability")
        assertClose(d, actual.difficulty, "$what difficulty")
        assertClose(sf, actual.stabilityFast, "$what stabilityFast")
    }

    @Test
    fun firstReviewPerGradeMatchesReference() {
        assertMemory(0.1104, 6.1686, 0.08832, fsrs.nextMemory(MemoryState.EMPTY, 0.0, 1), "again")
        assertMemory(2.2395, 5.26127831273, 1.7916, fsrs.nextMemory(MemoryState.EMPTY, 0.0, 2), "hard")
        assertMemory(3.9221, 3.53072398128, 3.13768, fsrs.nextMemory(MemoryState.EMPTY, 0.0, 3), "good")
        assertMemory(11.7841, 1.0, 9.42728, fsrs.nextMemory(MemoryState.EMPTY, 0.0, 4), "easy")
    }

    @Test
    fun retrievabilityMatchesReference() {
        val m = MemoryState(stability = 10.0, difficulty = 5.0, stabilityFast = 8.0)
        val expected = listOf(
            0.0 to 0.99999,
            1.0 to 0.958618716001,
            5.0 to 0.931813975781,
            10.0 to 0.909625649318,
            30.0 to 0.859410090615,
            100.0 to 0.791659057754,
            365.0 to 0.716858319127,
        )
        for ((t, r) in expected) {
            assertClose(r, fsrs.retrievability(t, m), "R(t=$t)")
        }
    }

    @Test
    fun desiredRetentionIntervalsMatchReference() {
        val m = MemoryState(stability = 10.0, difficulty = 5.0, stabilityFast = 8.0)
        val expected = listOf(
            0.7 to 493.344390741,
            0.8 to 86.6534666396,
            0.9 to 12.7508019449,
            0.95 to 2.04610246232,
            0.99 to 0.0029574449844,
        )
        for ((dr, days) in expected) {
            assertClose(days, fsrs.intervalDays(m, dr), "interval(dr=$dr)")
        }
    }

    /** Each step: grade, elapsed days before it, and expected memory and 0.9-retention interval. */
    private data class Step(
        val grade: Int,
        val elapsed: Double,
        val s: Double,
        val d: Double,
        val sf: Double,
        val interval: Double,
    )

    private fun runSequence(steps: List<Step>) {
        var memory = MemoryState.EMPTY
        steps.forEachIndexed { i, step ->
            memory = fsrs.nextMemory(memory, step.elapsed, step.grade)
            val what = "step $i grade ${step.grade}"
            assertMemory(step.s, step.d, step.sf, memory, what)
            assertClose(step.interval, fsrs.intervalDays(memory, 0.9), "$what interval")
        }
    }

    @Test
    fun goodSteadySequenceMatchesReference() = runSequence(
        listOf(
            Step(3, 0.0, 3.9221, 3.53072398128, 3.13768, 4.7777218069),
            Step(3, 1.0, 8.21439397962, 3.4977167432, 135.769957849, 18.0046462869),
            Step(3, 3.0, 14.4098847193, 3.46503957751, 373.490413051, 38.1384566358),
            Step(3, 7.0, 24.6743123798, 3.43268918347, 687.821290127, 73.3645246439),
            Step(3, 14.0, 41.6260465696, 3.40066229338, 1082.75592271, 134.263883859),
            Step(3, 30.0, 72.1012396459, 3.36895567218, 1588.47748149, 247.764922135),
        ),
    )

    @Test
    fun hardThenEasySequenceMatchesReference() = runSequence(
        listOf(
            Step(2, 0.0, 2.2395, 5.26127831273, 1.7916, 0.597461173074),
            Step(4, 2.0, 6.46829778925, 3.29236611077, 115.773067997, 13.9045598458),
            Step(2, 4.0, 10.6793425799, 5.97750913757, 279.083659934, 12.72994745),
            Step(4, 9.0, 21.4975636796, 4.29142001502, 523.922868702, 49.3826247831),
            Step(3, 20.0, 42.404184143, 4.25080581661, 911.449714396, 109.730029788),
        ),
    )

    @Test
    fun lapseRecoverySequenceMatchesReference() = runSequence(
        listOf(
            Step(3, 0.0, 3.9221, 3.53072398128, 3.13768, 4.7777218069),
            Step(3, 3.0, 9.84870506711, 3.4977167432, 163.40433516, 22.8841006471),
            Step(1, 10.0, 2.35871246275, 8.90359415192, 0.857399481532, 0.0268121831318),
            Step(3, 2.0, 4.96557833099, 8.81685821214, 34.2557778206, 1.20024206354),
            Step(3, 5.0, 9.32676072802, 8.73098963176, 106.665524096, 4.08922506452),
        ),
    )

    @Test
    fun againStreakSequenceMatchesReference() = runSequence(
        listOf(
            Step(1, 0.0, 0.1104, 6.1686, 0.08832, 3.82756474679e-05),
            Step(1, 1.0, 0.0670695693208, 8.04761766126, 0.0165676288982, 3.97515010464e-06),
            Step(1, 1.0, 0.0456352501547, 8.75305862007, 0.00343715016933, 6.24945298622e-07),
            Step(1, 1.0, 0.0331327714458, 9.09297561386, 0.000754326177658, 1.14044323762e-07),
        ),
    )

    @Test
    fun easyLongSequenceMatchesReference() = runSequence(
        listOf(
            Step(4, 0.0, 11.7841, 1.0, 9.42728, 53.8695131623),
            Step(4, 5.0, 20.6863220131, 1.0, 313.255535661, 111.690922549),
            Step(4, 20.0, 38.6935980943, 1.0, 923.598115553, 227.434588878),
            Step(4, 60.0, 79.6488865172, 1.0, 1795.69805022, 496.448556928),
            Step(4, 180.0, 181.844094678, 1.0, 3002.76443137, 1182.05035702),
        ),
    )
}
