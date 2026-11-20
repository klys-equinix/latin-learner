package com.example.latinlearner.fsrs

import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/*
 * FSRS-7 memory model, ported from open-spaced-repetition/fsrs-rs:
 *   src/model.rs, src/model_v7.rs, src/simulation.rs (state bounds).
 * Default weights are the FSRS-7 DEFAULT_PARAMETERS of fsrs-rs, which is the
 * array Anki's scheduler uses. Only the scheduling path is ported (no optimizer).
 */

private const val S_MIN = 0.0001
private const val S_MAX = 36500.0
private const val D_MIN = 1.0
private const val D_MAX = 10.0

val FSRS7_DEFAULT_WEIGHTS: DoubleArray = doubleArrayOf(
    0.1104, 2.2395, 3.9221, 11.7841, 6.1686, 0.6457, 3.6807, 1.9795, 0.0, 1.3826,
    0.7024, 0.5999, 0.8146, 0.6398, 1.0, 1.3207, 0.6707, 3.8668, 0.4416, 0.0934,
    1.8631, 0.6162, 1.0869, 0.1567, 0.0801, 0.2421, 0.9464, 0.1433, 0.7145, 0.0,
    0.5667, 0.3734, 0.5333, 0.3048,
)

/** Per-card memory. [stability] and [stabilityFast] are in days; [difficulty] is 1..10. */
data class MemoryState(val stability: Double, val difficulty: Double, val stabilityFast: Double) {
    companion object {
        val EMPTY = MemoryState(0.0, 0.0, 0.0)
    }
}

class Fsrs(private val w: DoubleArray = FSRS7_DEFAULT_WEIGHTS) {
    init {
        require(w.size == 34) { "FSRS-7 expects 34 weights, got ${w.size}" }
    }

    /** Stability after the first review with [grade] (1..4). */
    fun initialStability(grade: Int): Double = w[grade.coerceIn(1, 4) - 1].coerceIn(S_MIN, S_MAX)

    /** Difficulty after the first review with [grade] (1..4), clamped to 1..10. */
    fun initialDifficulty(grade: Int): Double = rawInitialDifficulty(grade).coerceIn(D_MIN, D_MAX)

    private fun rawInitialDifficulty(grade: Int): Double =
        w[4] - exp(w[5] * (grade.coerceIn(1, 4) - 1)) + 1

    /** Probability of recall [t] days after the last review. */
    fun retrievability(t: Double, m: MemoryState): Double {
        val time = max(0.0, t)
        val s = max(m.stability, S_MIN)
        val sFast = max(m.stabilityFast, S_MIN)
        val d = m.difficulty.coerceIn(D_MIN, D_MAX)

        val r1 = fastRecall(time, sFast)

        val decay2 = -w[24].coerceIn(0.01, 0.95)
        val factor2 = w[26].pow(1 / decay2) - 1
        val dTimescale = exp((d - 5) * (w[32] - 0.3))
        val r2 = (1 + factor2 * dTimescale * (time / s)).pow(decay2)

        val weight1 = w[27] * sFast.pow(-w[29])
        val weight2 = w[28] * s.pow(w[30]) * exp((d - 5) * (w[31] - 0.5))
        val retention = (weight1 * r1 + weight2 * r2) / (weight1 + weight2)
        return retention * (1 - 2e-5) + 1e-5
    }

    private fun fastRecall(t: Double, sFast: Double): Double {
        val decay1 = -(w[23] * sFast.pow(w[33] - 0.3)).coerceIn(0.01, 0.95)
        val factor1 = exp(min(ln(w[25]) / decay1, 60.0)) - 1
        return (1 + factor1 * (t / sFast)).pow(decay1)
    }

    /**
     * Memory after a review with [grade] (1..4), [elapsedDays] since the previous
     * review. A card with no memory yet (stability 0) takes the first-review values.
     */
    fun nextMemory(prev: MemoryState, elapsedDays: Double, grade: Int): MemoryState {
        val g = grade.coerceIn(1, 4)
        if (prev.stability <= 0.0) {
            val s = initialStability(g)
            return MemoryState(s, initialDifficulty(g), (s * 0.8).coerceIn(S_MIN, S_MAX))
        }
        val last = MemoryState(
            prev.stability.coerceIn(S_MIN, S_MAX),
            prev.difficulty.coerceIn(D_MIN, D_MAX),
            prev.stabilityFast.coerceIn(S_MIN, S_MAX),
        )
        val r = retrievability(elapsedDays, last)
        val newSlow = stabilityAfter(7, last.stability, last.difficulty, r, g)
        val rFast = fastRecall(max(0.0, elapsedDays), last.stabilityFast)
        val fast0 = stabilityAfter(15, last.stabilityFast, last.difficulty, rFast, g)
        val newFast = if (g == 1) min(fast0, newSlow * 0.8) else fast0
        return MemoryState(
            stability = newSlow,
            difficulty = nextDifficulty(last.difficulty, g, r),
            stabilityFast = newFast.coerceIn(S_MIN, S_MAX),
        )
    }

    /** Days until recall probability falls to [desiredRetention]. Bisection on the forgetting curve. */
    fun intervalDays(m: MemoryState, desiredRetention: Double): Double {
        val target = desiredRetention.coerceIn(0.0001, 0.9999)
        if (target >= 0.9999) return 0.0
        val state = MemoryState(
            m.stability.coerceIn(S_MIN, S_MAX),
            m.difficulty.coerceIn(D_MIN, D_MAX),
            m.stabilityFast.coerceIn(S_MIN, S_MAX),
        )
        var low = 0.0
        var high = max(max(state.stability, state.stabilityFast), 1.0)
        while (retrievability(high, state) > target && high < S_MAX) {
            high = min(high * 2, S_MAX)
        }
        repeat(50) {
            val mid = (low + high) / 2
            if (retrievability(mid, state) > target) low = mid else high = mid
        }
        return ((low + high) / 2).coerceIn(0.0, S_MAX)
    }

    /**
     * Stability update shared by the slow and fast components. [start] selects the
     * weight block: 7 for the slow stability, 15 for the fast one.
     */
    private fun stabilityAfter(start: Int, s: Double, d: Double, r: Double, g: Int): Double {
        val hardPenalty = if (g == 2) w[start + 6] else 1.0
        val easyBonus = if (g == 4) w[start + 7] else 1.0
        val failS = w[start + 3] * ((s + 1).pow(w[start + 4]) - 1) * exp((1 - r) * w[start + 5])
        val pls = min(s, failS)
        val sinc = exp(w[start] - 1.5) * (11 - d) * s.pow(-w[start + 1]) *
            (exp((1 - r) * w[start + 2]) - 1) * hardPenalty * easyBonus + 1
        val success = max(pls, s * sinc)
        return (if (g > 1) success else pls).coerceIn(S_MIN, S_MAX)
    }

    private fun nextDifficulty(d: Double, g: Int, retention: Double): Double {
        var delta = -w[6] * (g - 3)
        if (g == 1) delta *= (retention + 0.1)
        val damped = d + (10 - d) * delta / 9
        return (rawInitialDifficulty(4) * 0.01 + damped * 0.99).coerceIn(D_MIN, D_MAX)
    }
}
