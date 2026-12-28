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
import kotlinx.coroutines.flow.Flow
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
        val textByVerse = latin.verseTexts().associate { it.id to it.textId }
        dao.markRead(
            verseIds.map { id ->
                ReadVerseEntity(id, textByVerse[id] ?: 0, now)
            },
        )
        recordContexts()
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
        recordContexts() // also covers verses read before contexts existed
        val contexts = dao.allContexts()
            .groupBy { it.form }
            .mapValues { (_, rows) ->
                rows.sortedBy { it.verseId }.map { WordContext(it.phrase, it.hitStart, it.hitEnd) }
            }
        return Wordbase.build(
            verses = latin.allVerses(),
            readIds = dao.readVerseIds().toSet(),
            idioms = latin.allIdioms(),
            words = latin.allWordInfos().associateBy { it.form },
            excluded = dao.excludedKeys().toSet(),
            contexts = contexts,
        )
    }

    /** Stores phrases for read verses, up to [WordContexts.MAX_PER_WORD] per word. Existing rows are kept. */
    private suspend fun recordContexts() {
        val readIds = dao.readVerseIds().toSet()
        if (readIds.isEmpty()) return
        val readVerses = latin.allVerses().filter { it.id in readIds }
        val rows = WordContexts.plan(readVerses, dao.allContexts())
        if (rows.isNotEmpty()) dao.insertContexts(rows)
    }

    /** Creates missing cards for [items] and returns their current rows keyed by card key. */
    suspend fun cardsFor(items: List<WordbaseItem>): Map<String, CardEntity> {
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
        val wanted = items.map { it.key }.toSet()
        return dao.allCards().filter { it.cardKey in wanted }.associateBy { it.cardKey }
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

    companion object {
        fun create(context: Context): WordbaseRepository =
            WordbaseRepository(LatinDatabase.get(context).dao(), WordbaseDatabase.get(context))
    }
}
