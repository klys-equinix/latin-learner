package com.example.latinlearner.data.wordbase

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.latinlearner.fsrs.CardState
import com.example.latinlearner.fsrs.MemoryState
import com.example.latinlearner.fsrs.SchedCard

/** A verse the user has marked as read. Lives in user.db, never in the content asset. */
@Entity(tableName = "read_verses")
data class ReadVerseEntity(
    @PrimaryKey @ColumnInfo(name = "verse_id") val verseId: Int,
    @ColumnInfo(name = "text_id") val textId: Int,
    @ColumnInfo(name = "read_at") val readAt: Long,
)

/** A wordbase item the user removed manually. Key is a card key (see [Wordbase]). */
@Entity(tableName = "excluded_items")
data class ExcludedItemEntity(
    @PrimaryKey @ColumnInfo(name = "card_key") val cardKey: String,
)

/** FSRS card for one wordbase item. Kept when the item leaves the wordbase, so history survives. */
@Entity(tableName = "cards", indices = [Index(value = ["due"])])
data class CardEntity(
    @PrimaryKey @ColumnInfo(name = "card_key") val cardKey: String,
    val kind: String,
    val state: String,
    @ColumnInfo(name = "step_index") val stepIndex: Int,
    val due: Long,
    @ColumnInfo(name = "last_review") val lastReview: Long?,
    val stability: Double,
    @ColumnInfo(name = "stability_fast") val stabilityFast: Double,
    val difficulty: Double,
    val reps: Int,
    val lapses: Int,
)

/** One row per answer. Kept for a later parameter optimizer. */
@Entity(tableName = "review_log", indices = [Index(value = ["card_key"])])
data class ReviewLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "card_key") val cardKey: String,
    val grade: Int,
    @ColumnInfo(name = "reviewed_at") val reviewedAt: Long,
    @ColumnInfo(name = "elapsed_days") val elapsedDays: Double,
    @ColumnInfo(name = "state_before") val stateBefore: String,
)

/**
 * A phrase a word was read in, kept up to 3 per word. [hitStart]/[hitEnd] mark the word
 * inside [phrase] (end exclusive) so the UI can highlight it.
 */
@Entity(tableName = "word_contexts", primaryKeys = ["form", "verse_id"])
data class WordContextEntity(
    val form: String,
    @ColumnInfo(name = "verse_id") val verseId: Int,
    val phrase: String,
    @ColumnInfo(name = "hit_start") val hitStart: Int,
    @ColumnInfo(name = "hit_end") val hitEnd: Int,
)

/**
 * Weekly reading goal. Single row (id = 1). [storedAt] marks the start of the current
 * goal week; on the first launch after a Sunday the goal is recalculated from the
 * verses read since [storedAt]. [overridden] pauses recalculation while the user
 * sets the goal manually.
 */
@Entity(tableName = "weekly_goal")
data class WeeklyGoalEntity(
    @PrimaryKey val id: Int,
    @ColumnInfo(name = "stored_at") val storedAt: Long,
    @ColumnInfo(name = "verse_count") val verseCount: Int,
    @ColumnInfo(name = "overridden", defaultValue = "0") val overridden: Boolean,
)

val CardEntity.cardState: CardState get() = CardState.valueOf(state)

fun CardEntity.toSched(): SchedCard = SchedCard(
    state = cardState,
    memory = MemoryState(stability, difficulty, stabilityFast),
    stepIndex = stepIndex,
    due = due,
    lastReview = lastReview,
    reps = reps,
    lapses = lapses,
)

fun SchedCard.applyTo(old: CardEntity): CardEntity = old.copy(
    state = state.name,
    stepIndex = stepIndex,
    due = due,
    lastReview = lastReview,
    stability = memory.stability,
    stabilityFast = memory.stabilityFast,
    difficulty = memory.difficulty,
    reps = reps,
    lapses = lapses,
)
