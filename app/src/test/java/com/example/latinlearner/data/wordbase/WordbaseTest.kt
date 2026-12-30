package com.example.latinlearner.data.wordbase

import com.example.latinlearner.data.IdiomEntity
import com.example.latinlearner.data.VerseEntity
import com.example.latinlearner.data.WordInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WordbaseTest {
    private val verses = listOf(
        VerseEntity(1, 1, 1, "Et dixit eis", "m1", "l1"),
        VerseEntity(2, 1, 2, "Et dixit", "m2", "l2"),
        VerseEntity(3, 2, 1, "Ecce homo", "m3", "l3"),
    )
    private val idioms = listOf(
        IdiomEntity(1, 1, "dixit eis", "powiedział im", "", 4, 13),
        IdiomEntity(2, 2, "Dixit  eis", "inne tłumaczenie", "", 0, 0),
    )
    private val words = listOf("et", "dixit", "eis", "ecce", "homo").associateWith {
        WordInfo(it, "tłum $it", false, "lemat $it", "tłum lematu")
    }

    private fun build(readIds: Set<Int>, excluded: Set<String> = emptySet()) = Wordbase.build(
        readVerses = verses.filter { it.id in readIds },
        idioms = idioms.filter { it.verseId in readIds },
        words = words,
        excluded = excluded,
    )

    @Test
    fun repeatedWordsAppearOnce() {
        val keys = build(setOf(1, 2)).filter { it.kind == ItemKind.WORD }.map { it.key }
        assertEquals(listOf("w:et", "w:dixit", "w:eis"), keys)
    }

    @Test
    fun wordsOnlyFromReadVersesAreIncluded() {
        val keys = build(setOf(1)).map { it.key }
        assertFalse("w:ecce" in keys)
        assertFalse("w:homo" in keys)
    }

    @Test
    fun idiomsWithDifferentSpacingAndCaseCollapse() {
        val idiomItems = build(setOf(1, 2)).filter { it.kind == ItemKind.IDIOM }
        assertEquals(1, idiomItems.size)
        assertEquals("i:dixit eis", idiomItems.single().key)
        assertEquals("powiedział im", idiomItems.single().back)
        assertEquals(setOf(1), idiomItems.single().chapters)
    }

    @Test
    fun chaptersAreCollectedPerItem() {
        val dixit = build(setOf(1, 3)).single { it.key == "w:dixit" }
        assertEquals(setOf(1), dixit.chapters)
        val homo = build(setOf(3)).single { it.key == "w:homo" }
        assertEquals(setOf(2), homo.chapters)
    }

    @Test
    fun excludedItemsAreFlaggedNotDropped() {
        val items = build(setOf(1, 2), excluded = setOf("w:eis"))
        assertTrue(items.single { it.key == "w:eis" }.excluded)
        assertFalse(items.single { it.key == "w:et" }.excluded)
    }

    @Test
    fun unmarkingAllVersesEmptiesWordbase() {
        assertTrue(build(emptySet()).isEmpty())
    }

    @Test
    fun contextsAreAttachedToTheirWord() {
        val ctx = WordContext("Et dixit eis", 0, 2)
        val items = Wordbase.build(
            readVerses = verses.filter { it.id == 1 },
            idioms = emptyList(),
            words = words,
            excluded = emptySet(),
            contexts = mapOf("et" to listOf(ctx)),
        )
        assertEquals(listOf(ctx), items.single { it.key == "w:et" }.contexts)
        assertTrue(items.single { it.key == "w:dixit" }.contexts.isEmpty())
    }

    @Test
    fun wordWithoutDictionaryEntryIsSkipped() {
        val items = Wordbase.build(
            readVerses = verses.filter { it.id == 1 },
            idioms = emptyList(),
            words = emptyMap(),
            excluded = emptySet(),
        )
        assertNull(items.firstOrNull { it.key == "w:et" })
    }

    @Test
    fun vocabularyIsSharedAcrossTextsWhileChaptersStayDistinct() {
        // Text 2 has its own chapter 1 (id 3) and reuses the word "dixit".
        val otherText = listOf(VerseEntity(4, 3, 1, "Dixit homo", null, "l4"))
        val readIds = setOf(1, 4)
        val items = Wordbase.build(
            readVerses = (verses + otherText).filter { it.id in readIds },
            idioms = emptyList(),
            words = words,
            excluded = emptySet(),
        )
        val dixit = items.single { it.key == "w:dixit" }
        assertEquals(setOf(1, 3), dixit.chapters)
        assertEquals(setOf(3), items.single { it.key == "w:homo" }.chapters)
    }

    @Test
    fun modernTranslationMayBeMissing() {
        val verse = VerseEntity(5, 2, 1, "Ecce", null, "l5")
        assertNull(verse.modernTranslation)
        assertEquals("l5", verse.literaryTranslation)
    }
}
