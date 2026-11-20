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

@Dao
interface LatinDao {
    @Query("SELECT * FROM verses WHERE chapter = :chapter ORDER BY verse")
    suspend fun versesByChapter(chapter: Int): List<VerseEntity>

    @Query("SELECT COUNT(DISTINCT chapter) FROM verses")
    suspend fun chapterCount(): Int

    @Query(
        "SELECT i.* FROM idioms i JOIN verses v ON v.id = i.verse_id " +
            "WHERE v.chapter = :chapter ORDER BY i.verse_id, i.start_char"
    )
    suspend fun idiomsByChapter(chapter: Int): List<IdiomEntity>

    @Query(
        "SELECT f.form AS form, f.translation AS form_translation, f.low_confidence AS low_confidence, " +
            "l.headword AS headword, l.translation AS lemma_translation " +
            "FROM forms f JOIN lemmas l ON l.id = f.lemma_id WHERE f.form = :form"
    )
    suspend fun findForm(form: String): WordInfo?

    @Query("SELECT * FROM verses ORDER BY id")
    suspend fun allVerses(): List<VerseEntity>

    @Query("SELECT * FROM idioms ORDER BY id")
    suspend fun allIdioms(): List<IdiomEntity>

    @Query(
        "SELECT f.form AS form, f.translation AS form_translation, f.low_confidence AS low_confidence, " +
            "l.headword AS headword, l.translation AS lemma_translation " +
            "FROM forms f JOIN lemmas l ON l.id = f.lemma_id"
    )
    suspend fun allWordInfos(): List<WordInfo>
}
