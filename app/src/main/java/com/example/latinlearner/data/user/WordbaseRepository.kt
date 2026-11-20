package com.example.latinlearner.data.user

import android.content.Context
import androidx.room.withTransaction
import com.example.latinlearner.data.LatinDao
import com.example.latinlearner.data.LatinDatabase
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
    private val db: UserDatabase,
    private val scheduler: Scheduler = Scheduler(),
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val user = db.dao()

    fun readVerseIds(): Flow<Set<Int>> = user.readVerseIdsFlow().map { it.toSet() }

    suspend fun markRead(verseIds: Collection<Int>) {
        if (verseIds.isEmpty()) return
        val now = clock()
        user.markRead(verseIds.map { ReadVerseEntity(it, now) })
    }

    suspend fun unmarkRead(verseIds: Collection<Int>) {
        if (verseIds.isEmpty()) return
        user.unmarkRead(verseIds.toList())
    }

    /** Removes a whole chapter from the wordbase by unmarking its verses. */
    suspend fun unmarkChapter(chapter: Int) = unmarkRead(latin.versesByChapter(chapter).map { it.id })

    /** Removes one item from the wordbase (excluded = true) or restores it. */
    suspend fun setExcluded(key: String, excluded: Boolean) {
        if (excluded) user.exclude(ExcludedItemEntity(key)) else user.restore(key)
    }

    /** Full wordbase from read verses. Excluded items are returned with [WordbaseItem.excluded] set. */
    suspend fun wordbase(): List<WordbaseItem> = Wordbase.build(
        verses = latin.allVerses(),
        readIds = user.readVerseIds().toSet(),
        idioms = latin.allIdioms(),
        words = latin.allWordInfos().associateBy { it.form },
        excluded = user.excludedKeys().toSet(),
    )

    /** Creates missing cards for [items] and returns their current rows keyed by card key. */
    suspend fun cardsFor(items: List<WordbaseItem>): Map<String, CardEntity> {
        val now = clock()
        user.insertCards(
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
        return user.allCards().filter { it.cardKey in wanted }.associateBy { it.cardKey }
    }

    /** Applies an answer to the card, logs it, and returns the updated card. */
    suspend fun review(key: String, grade: Grade): CardEntity {
        val now = clock()
        val old = user.card(key) ?: error("No card for $key")
        val before: SchedCard = old.toSched()
        val after = scheduler.review(before, grade, now)
        val updated = after.applyTo(old)
        val elapsed = before.lastReview?.let { (now - it) / DAY_MS.toDouble() } ?: 0.0
        db.withTransaction {
            user.updateCard(updated)
            user.insertLog(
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
        return user.newReviewsSince(midnight)
    }

    companion object {
        fun create(context: Context): WordbaseRepository =
            WordbaseRepository(LatinDatabase.get(context).dao(), UserDatabase.get(context))
    }
}
