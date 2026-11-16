package com.example.latinlearner.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "verses", indices = [Index(value = ["chapter"])])
data class VerseEntity(
    @PrimaryKey val id: Int,
    val chapter: Int,
    val verse: Int,
    val latin: String,
    @ColumnInfo(name = "machine_translation") val machineTranslation: String,
    @ColumnInfo(name = "literary_translation") val literaryTranslation: String,
)

@Entity(tableName = "lemmas")
data class LemmaEntity(
    @PrimaryKey val id: Int,
    val headword: String,
    val translation: String,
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
