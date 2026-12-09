package com.example.latinlearner.data.wordbase

import com.example.latinlearner.data.VerseEntity
import com.example.latinlearner.text.Token
import com.example.latinlearner.text.tokenize
import kotlin.math.max
import kotlin.math.min

/** A phrase cut from a verse. [hitStart]/[hitEnd] locate the word inside [text] (end exclusive). */
data class Phrase(val text: String, val hitStart: Int, val hitEnd: Int)

/** Records the phrases a word was read in. Pure: no database access. */
object WordContexts {
    const val MAX_PER_WORD = 3

    /** Words kept on each side of the hit when cutting a phrase. */
    const val RADIUS = 3

    /** Phrase around token [index]: up to [RADIUS] words on each side, original punctuation kept. */
    fun phraseAround(latin: String, tokens: List<Token>, index: Int): Phrase {
        val lo = max(0, index - RADIUS)
        val hi = min(tokens.lastIndex, index + RADIUS)
        val start = tokens[lo].start
        val end = tokens[hi].end
        val hit = tokens[index]
        return Phrase(latin.substring(start, end), hit.start - start, hit.end - start)
    }

    /**
     * New context rows for [readVerses] (in verse order) given the [existing] rows.
     * Rules: at most [MAX_PER_WORD] phrases per word form, at most one phrase per word per verse,
     * the first occurrence in a verse is used, and existing rows are never replaced.
     */
    fun plan(readVerses: List<VerseEntity>, existing: List<WordContextEntity>): List<WordContextEntity> {
        val counts = HashMap<String, Int>()
        val seen = HashSet<Pair<String, Int>>()
        for (row in existing) {
            counts.merge(row.form, 1, Int::plus)
            seen.add(row.form to row.verseId)
        }

        val out = ArrayList<WordContextEntity>()
        for (verse in readVerses) {
            val tokens = tokenize(verse.latin)
            tokens.forEachIndexed { index, token ->
                val key = token.key
                if ((counts[key] ?: 0) >= MAX_PER_WORD || (key to verse.id) in seen) return@forEachIndexed
                val phrase = phraseAround(verse.latin, tokens, index)
                out += WordContextEntity(key, verse.id, phrase.text, phrase.hitStart, phrase.hitEnd)
                counts.merge(key, 1, Int::plus)
                seen.add(key to verse.id)
            }
        }
        return out
    }
}
