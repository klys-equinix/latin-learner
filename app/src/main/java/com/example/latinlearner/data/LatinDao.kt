package com.example.latinlearner.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Query

/** Form joined with its lemma. */
data class WordInfo(
    val form: String,
    @ColumnInfo(name = "form_translation") val formTranslation: String,
    @ColumnInfo(name = "low_confidence") val lowConfidence: Boolean,
    val headword: String,
    @ColumnInfo(name = "lemma_translation") val lemmaTranslation: String,
)

/** Verse id with the text it belongs to (through its chapter). */
data class VerseInText(
    val id: Int,
    @ColumnInfo(name = "text_id") val textId: Int,
)

/** Total verse count for one text. */
data class TextVerseCount(
    @ColumnInfo(name = "text_id") val textId: Int,
    val count: Int,
)

@Dao
interface LatinDao {
    @Query("SELECT * FROM texts ORDER BY sort_order, id")
    suspend fun texts(): List<TextEntity>

    @Query("SELECT * FROM chapters ORDER BY text_id, number")
    suspend fun allChapters(): List<ChapterEntity>

    @Query("SELECT * FROM chapters WHERE text_id = :textId ORDER BY number")
    suspend fun chaptersOfText(textId: Int): List<ChapterEntity>

    @Query(
        "SELECT v.id AS id, c.text_id AS text_id FROM verses v JOIN chapters c ON c.id = v.chapter_id " +
            "WHERE v.id IN (:ids)"
    )
    suspend fun verseTextsForIds(ids: List<Int>): List<VerseInText>

    @Query("SELECT c.text_id AS text_id, COUNT(*) AS count FROM verses v JOIN chapters c ON c.id = v.chapter_id GROUP BY c.text_id")
    suspend fun verseCountsByText(): List<TextVerseCount>

    @Query("SELECT * FROM verses WHERE chapter_id = :chapterId ORDER BY verse")
    suspend fun versesOfChapter(chapterId: Int): List<VerseEntity>

    @Query(
        "SELECT i.* FROM idioms i JOIN verses v ON v.id = i.verse_id " +
            "WHERE v.chapter_id = :chapterId ORDER BY i.verse_id, i.start_char"
    )
    suspend fun idiomsOfChapter(chapterId: Int): List<IdiomEntity>

    @Query(
        "SELECT f.form AS form, f.translation AS form_translation, f.low_confidence AS low_confidence, " +
            "l.headword AS headword, l.translation AS lemma_translation " +
            "FROM forms f JOIN lemmas l ON l.id = f.lemma_id WHERE f.form = :form"
    )
    suspend fun findForm(form: String): WordInfo?

    @Query("SELECT * FROM verses WHERE id IN (:ids) ORDER BY id")
    suspend fun versesByIds(ids: List<Int>): List<VerseEntity>

    @Query("SELECT * FROM idioms WHERE verse_id IN (:ids) ORDER BY id")
    suspend fun idiomsForVerses(ids: List<Int>): List<IdiomEntity>

    @Query(
        "SELECT f.form AS form, f.translation AS form_translation, f.low_confidence AS low_confidence, " +
            "l.headword AS headword, l.translation AS lemma_translation " +
            "FROM forms f JOIN lemmas l ON l.id = f.lemma_id where not l.proper_noun"
    )
    suspend fun allWordInfos(): List<WordInfo>
}
