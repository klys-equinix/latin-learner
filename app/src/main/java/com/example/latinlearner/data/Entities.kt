package com.example.latinlearner.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** A text the user can read (e.g. a Gospel). Verse ids are global across texts. */
@Entity(tableName = "texts")
data class TextEntity(
    @PrimaryKey val id: Int,
    val title: String,
    @ColumnInfo(name = "sort_order") val sortOrder: Int,
    @ColumnInfo(name = "has_modern_translation") val hasModernTranslation: Boolean,
)

/** A chapter of a text. [id] is global and unique; [number] is the chapter number shown to the user. */
@Entity(tableName = "chapters", indices = [Index(value = ["text_id"])])
data class ChapterEntity(
    @PrimaryKey val id: Int,
    @ColumnInfo(name = "text_id") val textId: Int,
    val number: Int,
)

/** One verse. [modernTranslation] is optional; [literaryTranslation] is required. */
@Entity(tableName = "verses", indices = [Index(value = ["chapter_id"])])
data class VerseEntity(
    @PrimaryKey val id: Int,
    @ColumnInfo(name = "chapter_id") val chapterId: Int,
    val verse: Int,
    val latin: String,
    @ColumnInfo(name = "modern_translation") val modernTranslation: String?,
    @ColumnInfo(name = "literary_translation") val literaryTranslation: String,
)

@Entity(tableName = "lemmas")
data class LemmaEntity(
    @PrimaryKey val id: Int,
    val headword: String,
    val translation: String,
    @ColumnInfo(name = "proper_noun") val properNoun: Boolean,
)

@Entity(tableName = "forms", indices = [Index(value = ["lemma_id"])])
data class FormEntity(
    @PrimaryKey val form: String,
    @ColumnInfo(name = "lemma_id") val lemmaId: Int,
    val translation: String,
    @ColumnInfo(name = "low_confidence") val lowConfidence: Boolean,
)

@Entity(tableName = "idioms", indices = [Index(value = ["verse_id"])])
data class IdiomEntity(
    @PrimaryKey val id: Int,
    @ColumnInfo(name = "verse_id") val verseId: Int,
    val latin: String,
    val translation: String,
    val note: String,
    @ColumnInfo(name = "start_char") val startChar: Int,
    @ColumnInfo(name = "end_char") val endChar: Int,
)
