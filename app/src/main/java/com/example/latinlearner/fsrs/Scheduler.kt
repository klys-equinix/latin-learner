package com.example.latinlearner.fsrs

import kotlin.math.max
import kotlin.math.roundToLong
import kotlin.random.Random

const val MINUTE_MS = 60_000L
const val DAY_MS = 86_400_000L

private const val MAX_INTERVAL_DAYS = 36500.0

enum class Grade(val value: Int) { AGAIN(1), HARD(2), GOOD(3), EASY(4) }

enum class CardState { NEW, LEARNING, REVIEW, RELEARNING }

/**
 * Scheduling state of one card. [stepIndex] is the learning step the card is
 * waiting on while it is in LEARNING or RELEARNING; [due] is epoch millis.
 */
data class SchedCard(
    val state: CardState,
    val memory: MemoryState,
    val stepIndex: Int,
    val due: Long,
    val lastReview: Long?,
    val reps: Int,
    val lapses: Int,
) {
    companion object {
        fun newCard(now: Long) = SchedCard(CardState.NEW, MemoryState.EMPTY, 0, now, null, 0, 0)
    }
}

/**
 * Anki-style scheduler: short learning and relearning steps, then FSRS intervals.
 * Learning steps are handled here (as in Anki's FSRS mode); memory updates use the
 * FSRS-7 model in [Fsrs].
 */
class Scheduler(
    private val fsrs: Fsrs = Fsrs(),
    private val desiredRetention: Double = 0.9,
    private val learningSteps: List<Long> = listOf(MINUTE_MS, 10 * MINUTE_MS),
    private val relearningSteps: List<Long> = listOf(10 * MINUTE_MS),
    private val random: Random = Random.Default,
) {
    /** Returns the card after answering [grade] at time [now]. [fuzz] randomizes long intervals. */
    fun review(card: SchedCard, grade: Grade, now: Long, fuzz: Boolean = true): SchedCard {
        val elapsedDays = card.lastReview?.let { max(0.0, (now - it) / DAY_MS.toDouble()) } ?: 0.0
        val memory = fsrs.nextMemory(card.memory, elapsedDays, grade.value)
        val reps = card.reps + 1

        if (card.state == CardState.REVIEW) {
            return if (grade == Grade.AGAIN) {
                SchedCard(CardState.RELEARNING, memory, 0, now + relearningSteps.first(), now, reps, card.lapses + 1)
            } else {
                graduate(memory, now, reps, card.lapses, fuzz)
            }
        }

        val steps = if (card.state == CardState.RELEARNING) relearningSteps else learningSteps
        val inSteps = if (card.state == CardState.RELEARNING) CardState.RELEARNING else CardState.LEARNING
        val index = card.stepIndex.coerceIn(0, steps.lastIndex)
        return when (grade) {
            Grade.AGAIN -> SchedCard(inSteps, memory, 0, now + steps.first(), now, reps, card.lapses)
            Grade.HARD -> SchedCard(inSteps, memory, index, now + steps[index], now, reps, card.lapses)
            Grade.GOOD -> if (index + 1 < steps.size) {
                SchedCard(inSteps, memory, index + 1, now + steps[index + 1], now, reps, card.lapses)
            } else {
                graduate(memory, now, reps, card.lapses, fuzz)
            }
            Grade.EASY -> graduate(memory, now, reps, card.lapses, fuzz)
        }
    }

    /** Milliseconds until due for each grade, without fuzz, so button labels are stable. */
    fun previewDelays(card: SchedCard, now: Long): Map<Grade, Long> =
        Grade.entries.associateWith { review(card, it, now, fuzz = false).due - now }

    private fun graduate(memory: MemoryState, now: Long, reps: Int, lapses: Int, fuzz: Boolean): SchedCard {
        val days = intervalWithFuzz(fsrs.intervalDays(memory, desiredRetention), fuzz)
        return SchedCard(CardState.REVIEW, memory, 0, now + (days * DAY_MS).toLong(), now, reps, lapses)
    }

    private fun intervalWithFuzz(rawDays: Double, fuzz: Boolean): Double {
        var days = rawDays
        if (fuzz && days >= 2.5) {
            val spread = days * 0.05
            days = days - spread + random.nextDouble() * 2 * spread
        }
        return days.roundToLong().coerceIn(1L, MAX_INTERVAL_DAYS.toLong()).toDouble()
    }
}
