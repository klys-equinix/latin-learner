package com.example.latinlearner.data.wordbase

import com.example.latinlearner.data.IdiomEntity
import com.example.latinlearner.data.VerseEntity
import com.example.latinlearner.data.WordInfo
import com.example.latinlearner.text.tokenize

enum class ItemKind { WORD, IDIOM }

/** A recorded phrase a word was read in, with the word's position in it. */
data class WordContext(val phrase: String, val hitStart: Int, val hitEnd: Int)

/**
 * One unique wordbase entry. [key] is the card key: `w:<lowercased form>` for words,
 * `i:<normalised Latin>` for idioms. [chapters] are the chapter ids (of any text) where it occurs
 * in read verses. [contexts] are up to three recorded phrases (words only).
 */
data class WordbaseItem(
    val key: String,
    val kind: ItemKind,
    val front: String,
    val lemma: String?,
    val back: String,
    val lemmaTranslation: String?,
    val note: String,
    val lowConfidence: Boolean,
    val chapters: Set<Int>,
    val excluded: Boolean,
    val contexts: List<WordContext> = emptyList(),
) {
    val firstChapter: Int get() = chapters.min()
}

/**
 * Derives the wordbase from read verses. A word or idiom is in the wordbase when a read
 * verse contains it. Pure function: no database access.
 */
object Wordbase {
    fun wordKey(form: String): String = "w:" + form.lowercase()

    fun idiomKey(latin: String): String =
        "i:" + latin.lowercase().trim().replace(Regex("\\s+"), " ")

    /**
     * [readVerses] and [idioms] arrive pre-filtered to read verses (the DAO queries take the
     * read verse ids). Pure function: no database access.
     */
    fun build(
        readVerses: List<VerseEntity>,
        idioms: List<IdiomEntity>,
        words: Map<String, WordInfo>,
        excluded: Set<String>,
        contexts: Map<String, List<WordContext>> = emptyMap(),
    ): List<WordbaseItem> {
        val chapterOfVerse = readVerses.associate { it.id to it.chapterId }

        // Words: one entry per distinct form (shared by all texts), in order of first appearance.
        val chaptersByForm = readVerses
            .flatMap { verse -> tokenize(verse.latin).map { token -> token.key to verse.chapterId } }
            .groupBy({ it.first }, { it.second })
            .mapValues { it.value.toSet() }

        val wordItems = chaptersByForm.mapNotNull { (form, chapters) ->
            words[form]?.let { info ->
                val key = wordKey(form)
                WordbaseItem(
                    key = key,
                    kind = ItemKind.WORD,
                    front = form,
                    lemma = info.headword,
                    back = info.formTranslation,
                    lemmaTranslation = info.lemmaTranslation,
                    note = "",
                    lowConfidence = info.lowConfidence,
                    chapters = chapters,
                    excluded = key in excluded,
                    contexts = contexts[form].orEmpty(),
                )
            }
        }

        // Idioms: one entry per normalised Latin text; the first occurrence supplies the content.
        val idiomItems = idioms
            .mapNotNull { idiom -> chapterOfVerse[idiom.verseId]?.let { chapter -> idiom to chapter } }
            .groupBy({ (idiom, _) -> idiomKey(idiom.latin) })
            .map { (key, occurrences) ->
                val (firstIdiom, _) = occurrences.first()
                WordbaseItem(
                    key = key,
                    kind = ItemKind.IDIOM,
                    front = firstIdiom.latin,
                    lemma = null,
                    back = firstIdiom.translation,
                    lemmaTranslation = null,
                    note = firstIdiom.note,
                    lowConfidence = false,
                    chapters = occurrences.map { (_, chapter) -> chapter }.toSet(),
                    excluded = key in excluded,
                )
            }

        return wordItems + idiomItems
    }
}
