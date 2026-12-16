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

    fun build(
        verses: List<VerseEntity>,
        readIds: Set<Int>,
        idioms: List<IdiomEntity>,
        words: Map<String, WordInfo>,
        excluded: Set<String>,
        contexts: Map<String, List<WordContext>> = emptyMap(),
    ): List<WordbaseItem> {
        val readVerses = verses.filter { it.id in readIds }
        val chapterOfVerse = readVerses.associate { it.id to it.chapterId }
        val items = ArrayList<WordbaseItem>()

        // Words: one entry per distinct form (shared by all texts), in order of first appearance.
        val wordChapters = LinkedHashMap<String, MutableSet<Int>>()
        for (verse in readVerses) {
            for (token in tokenize(verse.latin)) {
                wordChapters.getOrPut(token.key) { linkedSetOf() }.add(verse.chapterId)
            }
        }
        for ((form, chapters) in wordChapters) {
            val info = words[form] ?: continue
            val key = wordKey(form)
            items += WordbaseItem(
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

        // Idioms: one entry per normalised Latin text; the first occurrence supplies the content.
        val idiomItems = LinkedHashMap<String, WordbaseItem>()
        for (idiom in idioms) {
            val chapter = chapterOfVerse[idiom.verseId] ?: continue
            val key = idiomKey(idiom.latin)
            val existing = idiomItems[key]
            idiomItems[key] = if (existing == null) {
                WordbaseItem(
                    key = key,
                    kind = ItemKind.IDIOM,
                    front = idiom.latin,
                    lemma = null,
                    back = idiom.translation,
                    lemmaTranslation = null,
                    note = idiom.note,
                    lowConfidence = false,
                    chapters = setOf(chapter),
                    excluded = key in excluded,
                )
            } else {
                existing.copy(chapters = existing.chapters + chapter)
            }
        }
        items += idiomItems.values
        return items
    }
}
