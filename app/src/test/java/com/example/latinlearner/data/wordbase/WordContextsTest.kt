package com.example.latinlearner.data.wordbase

import com.example.latinlearner.data.VerseEntity
import com.example.latinlearner.text.tokenize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WordContextsTest {
    private fun verse(id: Int, latin: String) = VerseEntity(id, 1, id, latin, "m", "l")

    @Test
    fun phraseWindowIsThreeWordsEitherSideWithHitOffsets() {
        val latin = "Et dixit eis ad eos ut venirent"
        val tokens = tokenize(latin)
        val p = WordContexts.phraseAround(latin, tokens, index = 5) // "ut"
        assertEquals("eis ad eos ut venirent", p.text)
        assertEquals("ut", p.text.substring(p.hitStart, p.hitEnd))
    }

    @Test
    fun phraseAtVerseStartIsClippedAndKeepsHit() {
        val latin = "Et dixit eis ad eos"
        val tokens = tokenize(latin)
        val p = WordContexts.phraseAround(latin, tokens, index = 0)
        assertEquals("Et dixit eis ad", p.text)
        assertEquals("Et", p.text.substring(p.hitStart, p.hitEnd))
    }

    @Test
    fun punctuationBetweenWordsIsKept() {
        val latin = "Dixit: ad eos, ut venirent."
        val tokens = tokenize(latin)
        val p = WordContexts.phraseAround(latin, tokens, index = 2) // "eos"
        assertTrue(p.text.contains(", ut"))
        assertEquals("eos", p.text.substring(p.hitStart, p.hitEnd))
    }

    @Test
    fun atMostThreePhrasesPerWord() {
        val verses = (1..5).map { verse(it, "et ecce homo $it") }
        val rows = WordContexts.plan(verses, existing = emptyList()).filter { it.form == "et" }
        assertEquals(3, rows.size)
        assertEquals(listOf(1, 2, 3), rows.map { it.verseId })
    }

    @Test
    fun onePhrasePerWordPerVerseUsingFirstOccurrence() {
        val latin = "et dixit et"
        val rows = WordContexts.plan(listOf(verse(1, latin)), existing = emptyList()).filter { it.form == "et" }
        assertEquals(1, rows.size)
        assertEquals(0, rows.single().hitStart)
    }

    @Test
    fun existingRowsCountTowardTheLimit() {
        val existing = listOf(
            WordContextEntity("et", 1, "et x", 0, 2),
            WordContextEntity("et", 2, "et y", 0, 2),
        )
        val rows = WordContexts.plan(listOf(verse(3, "et z"), verse(4, "et w")), existing)
            .filter { it.form == "et" }
        assertEquals(listOf(3), rows.map { it.verseId })
    }

    @Test
    fun existingRowsAreNotDuplicated() {
        val existing = listOf(WordContextEntity("et", 1, "et x", 0, 2))
        val rows = WordContexts.plan(listOf(verse(1, "et x")), existing)
        assertTrue(rows.none { it.form == "et" && it.verseId == 1 })
    }

    @Test
    fun skippedTokensDoNotShiftPhraseWindow() {
        // "et" is already at the cap, so it is skipped; "dixit" must still get a phrase
        // centred on itself, not on the skipped token before it.
        val existing = (1..WordContexts.MAX_PER_WORD).map { WordContextEntity("et", it, "et x", 0, 2) }
        val rows = WordContexts.plan(listOf(verse(4, "et dixit eis")), existing)
        val dixit = rows.single { it.form == "dixit" }
        assertEquals("dixit", dixit.phrase.substring(dixit.hitStart, dixit.hitEnd))
        assertTrue(rows.none { it.form == "et" })
    }

    @Test
    fun wordsOutsideReadVersesGetNoRows() {
        val rows = WordContexts.plan(emptyList(), existing = emptyList())
        assertTrue(rows.isEmpty())
    }
}
