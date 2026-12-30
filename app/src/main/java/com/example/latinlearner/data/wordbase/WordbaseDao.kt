package com.example.latinlearner.data.wordbase

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** Read verse count for one text. */
data class TextReadCount(
    @ColumnInfo(name = "text_id") val textId: Int,
    val count: Int,
)

@Dao
interface WordbaseDao {
    @Query("SELECT verse_id FROM read_verses")
    fun readVerseIdsFlow(): Flow<List<Int>>

    @Query("SELECT verse_id FROM read_verses")
    suspend fun readVerseIds(): List<Int>

    @Query("SELECT text_id, COUNT(*) AS count FROM read_verses GROUP BY text_id")
    fun readCountsByTextFlow(): Flow<List<TextReadCount>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun markRead(rows: List<ReadVerseEntity>)

    @Query("DELETE FROM read_verses WHERE verse_id IN (:ids)")
    suspend fun unmarkRead(ids: List<Int>)

    @Query("SELECT card_key FROM excluded_items")
    suspend fun excludedKeys(): List<String>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun exclude(row: ExcludedItemEntity)

    @Query("DELETE FROM excluded_items WHERE card_key = :key")
    suspend fun restore(key: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCards(rows: List<CardEntity>)

    @Query("SELECT * FROM cards WHERE card_key IN (:keys)")
    suspend fun cardsForKeys(keys: List<String>): List<CardEntity>

    @Query("SELECT * FROM cards WHERE card_key = :key")
    suspend fun card(key: String): CardEntity?

    @Update
    suspend fun updateCard(card: CardEntity)

    @Insert
    suspend fun insertLog(log: ReviewLogEntity)

    @Query("SELECT COUNT(*) FROM review_log WHERE state_before = 'NEW' AND reviewed_at >= :since")
    suspend fun newReviewsSince(since: Long): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertContexts(rows: List<WordContextEntity>)

    @Query("SELECT * FROM word_contexts")
    suspend fun allContexts(): List<WordContextEntity>

    @Query("SELECT * FROM weekly_goal WHERE id = 1")
    fun weeklyGoalFlow(): Flow<WeeklyGoalEntity?>

    @Query("SELECT * FROM weekly_goal WHERE id = 1")
    suspend fun weeklyGoal(): WeeklyGoalEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveWeeklyGoal(row: WeeklyGoalEntity)

    @Query("SELECT read_at FROM read_verses WHERE read_at >= :since ORDER BY read_at")
    suspend fun readTimesSince(since: Long): List<Long>

    @Query("SELECT COUNT(*) FROM read_verses WHERE read_at >= :since")
    fun readCountSinceFlow(since: Long): Flow<Int>
}
