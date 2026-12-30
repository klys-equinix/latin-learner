package com.example.latinlearner.data.wordbase

import android.content.Context
import androidx.room.withTransaction
import com.example.latinlearner.data.LatinDao
import com.example.latinlearner.data.ChapterEntity
import com.example.latinlearner.data.LatinDatabase
import com.example.latinlearner.data.TextEntity
import com.example.latinlearner.data.WordInfo
import com.example.latinlearner.fsrs.CardState
import com.example.latinlearner.fsrs.DAY_MS
import com.example.latinlearner.fsrs.Grade
import com.example.latinlearner.fsrs.Scheduler
import com.example.latinlearner.fsrs.SchedCard
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.util.Calendar

class WordbaseRepository(
    private val latin: LatinDao,
    private val db: WordbaseDatabase,
    private val scheduler: Scheduler = Scheduler(),
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val dao = db.dao()

    fun readVerseIds(): Flow<Set<Int>> = dao.readVerseIdsFlow().map { it.toSet() }

    /** Read verse counts per text id, for progress display. */
    fun readCountsByText(): Flow<Map<Int, Int>> =
        dao.readCountsByTextFlow().map { rows -> rows.associate { it.textId to it.count } }

    suspend fun markRead(verseIds: Collection<Int>) {
        if (verseIds.isEmpty()) return
        val now = clock()
        val textByVerse = latin.verseTextsForIds(verseIds.toList()).associate { it.id to it.textId }
        dao.markRead(
            verseIds.map { id ->
                ReadVerseEntity(id, textByVerse[id] ?: 0, now)
            },
        )
        recordContexts(verseIds)
    }

    suspend fun unmarkRead(verseIds: Collection<Int>) {
        if (verseIds.isEmpty()) return
        dao.unmarkRead(verseIds.toList())
    }

    /** Removes a whole chapter from the wordbase by unmarking its verses. */
    suspend fun unmarkChapter(chapterId: Int) = unmarkRead(latin.versesOfChapter(chapterId).map { it.id })

    /** All texts and chapters, for labels and the text picker. */
    suspend fun texts(): List<TextEntity> = latin.texts()
    suspend fun allChapters(): List<ChapterEntity> = latin.allChapters()

    /** Removes one item from the wordbase (excluded = true) or restores it. */
    suspend fun setExcluded(key: String, excluded: Boolean) {
        if (excluded) dao.exclude(ExcludedItemEntity(key)) else dao.restore(key)
    }

    /** Full wordbase from read verses. Excluded items are returned with [WordbaseItem.excluded] set. */
    suspend fun wordbase(): List<WordbaseItem> {
        val readIds = dao.readVerseIds()
        if (readIds.isEmpty()) return emptyList()
        val contexts = dao.allContexts()
            .groupBy { it.form }
            .mapValues { (_, rows) ->
                rows.sortedBy { it.verseId }.map { WordContext(it.phrase, it.hitStart, it.hitEnd) }
            }
        return Wordbase.build(
            readVerses = latin.versesByIds(readIds),
            idioms = latin.idiomsForVerses(readIds),
            words = latin.allWordInfos().associateBy { it.form },
            excluded = dao.excludedKeys().toSet(),
            contexts = contexts,
        )
    }

    /** Stores phrases for read verses, up to [WordContexts.MAX_PER_WORD] per word. Existing rows are kept. */
    private suspend fun recordContexts(readIds: Collection<Int>) {
        if (readIds.isEmpty()) return
        val rows = WordContexts.plan(latin.versesByIds(readIds.toList()), dao.allContexts())
        if (rows.isNotEmpty()) dao.insertContexts(rows)
    }

    /** Creates missing cards for [items] and returns their current rows keyed by card key. */
    suspend fun cardsFor(items: List<WordbaseItem>): Map<String, CardEntity> {
        if (items.isEmpty()) return emptyMap()
        val now = clock()
        dao.insertCards(
            items.map { item ->
                CardEntity(
                    cardKey = item.key,
                    kind = item.kind.name,
                    state = CardState.NEW.name,
                    stepIndex = 0,
                    due = now,
                    lastReview = null,
                    stability = 0.0,
                    stabilityFast = 0.0,
                    difficulty = 0.0,
                    reps = 0,
                    lapses = 0,
                )
            },
        )
        return dao.cardsForKeys(items.map { it.key }).associateBy { it.cardKey }
    }

    /** Applies an answer to the card, logs it, and returns the updated card. */
    suspend fun review(key: String, grade: Grade): CardEntity {
        val now = clock()
        val old = dao.card(key) ?: error("No card for $key")
        val before: SchedCard = old.toSched()
        val after = scheduler.review(before, grade, now)
        val updated = after.applyTo(old)
        val elapsed = before.lastReview?.let { (now - it) / DAY_MS.toDouble() } ?: 0.0
        db.withTransaction {
            dao.updateCard(updated)
            dao.insertLog(
                ReviewLogEntity(
                    cardKey = key,
                    grade = grade.value,
                    reviewedAt = now,
                    elapsedDays = elapsed,
                    stateBefore = old.state,
                ),
            )
        }
        return updated
    }

    /** Dictionary entry for a word form, the same lookup the reader uses on tap. */
    suspend fun wordInfo(form: String): WordInfo? = latin.findForm(form)

    fun previewDelays(card: CardEntity): Map<Grade, Long> =
        scheduler.previewDelays(card.toSched(), clock())

    /** Number of first-time (NEW) answers since local midnight, for the daily new-card cap. */
    suspend fun newReviewsToday(): Int {
        val midnight = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        return dao.newReviewsSince(midnight)
    }

    /**
     * Creates the weekly goal on first launch, then recalculates it if a Sunday
     * has passed since it was stored. Safe to call on every app open.
     */
    suspend fun ensureWeeklyGoal(now: Long = clock()): WeeklyGoalEntity {
        val existing = dao.weeklyGoal()
        if (existing == null) {
            val created = WeeklyGoalEntity(
                id = 1,
                storedAt = now,
                verseCount = DEFAULT_WEEKLY_GOAL,
                overridden = false,
            )
            dao.saveWeeklyGoal(created)
            return created
        }
        val recalculated = recalculateWeeklyGoal(existing, dao.readTimesSince(existing.storedAt), now)
        if (recalculated != existing) dao.saveWeeklyGoal(recalculated)
        return recalculated
    }

    /** Sets the goal manually; recalculation stays paused until [resetWeeklyGoalAuto]. */
    suspend fun overrideWeeklyGoal(verseCount: Int, now: Long = clock()) {
        dao.saveWeeklyGoal(
            WeeklyGoalEntity(
                id = 1,
                storedAt = now,
                verseCount = clampWeeklyGoal(verseCount),
                overridden = true,
            ),
        )
    }

    /** Returns the goal to automatic recalculation, keeping its current value as the base. */
    suspend fun resetWeeklyGoalAuto(now: Long = clock()) {
        val current = dao.weeklyGoal() ?: return
        dao.saveWeeklyGoal(current.copy(storedAt = now, overridden = false))
    }

    fun weeklyGoalFlow(): Flow<WeeklyGoalEntity?> = dao.weeklyGoalFlow()

    /** Live weekly progress: verses read since the goal week started, against the goal. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun weeklyProgress(): Flow<WeeklyProgress?> =
        dao.weeklyGoalFlow().flatMapLatest { goal ->
          goal?.let {
              dao.readCountSinceFlow(it.storedAt).map { count -> WeeklyProgress(count, it.verseCount) }
          } ?: flowOf(null)
        }

    companion object {
        fun create(context: Context): WordbaseRepository =
            WordbaseRepository(LatinDatabase.get(context).dao(), WordbaseDatabase.get(context))
    }
}
