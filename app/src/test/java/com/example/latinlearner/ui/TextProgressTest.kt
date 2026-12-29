package com.example.latinlearner.ui

import com.example.latinlearner.data.TextEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class TextProgressTest {
    private fun text(id: Int) = TextEntity(id, "Text $id", id, false)

    @Test
    fun pairsReadCountsWithTotalsPerText() {
        val progress = combineProgress(
            texts = listOf(text(1), text(2)),
            totals = mapOf(1 to 100, 2 to 50),
            readCounts = mapOf(1 to 30, 2 to 10),
        )
        assertEquals(TextProgress(30, 100), progress[1])
        assertEquals(TextProgress(10, 50), progress[2])
    }

    @Test
    fun missingCountsDefaultToZero() {
        val progress = combineProgress(
            texts = listOf(text(1), text(2)),
            totals = mapOf(1 to 100),
            readCounts = emptyMap(),
        )
        assertEquals(TextProgress(0, 100), progress[1])
        assertEquals(TextProgress(0, 0), progress[2])
    }

    @Test
    fun readsForUnknownTextsAreIgnored() {
        // Read rows whose text is not in the list (e.g. text_id = 0 before backfill)
        // must not create progress entries.
        val progress = combineProgress(
            texts = listOf(text(1)),
            totals = mapOf(1 to 100),
            readCounts = mapOf(0 to 7, 1 to 3),
        )
        assertEquals(mapOf(1 to TextProgress(3, 100)), progress)
    }

    @Test
    fun fractionIsShareOfVersesRead() {
        assertEquals(0.0, TextProgress(0, 100).readFraction().toDouble(), 0.0001)
        assertEquals(0.3, TextProgress(30, 100).readFraction().toDouble(), 0.0001)
        assertEquals(1.0, TextProgress(100, 100).readFraction().toDouble(), 0.0001)
    }

    @Test
    fun fractionIsZeroWhenTextHasNoVerses() {
        assertEquals(0.0, TextProgress(0, 0).readFraction().toDouble(), 0.0001)
    }

    @Test
    fun fractionNeverExceedsOne() {
        assertEquals(1.0, TextProgress(120, 100).readFraction().toDouble(), 0.0001)
    }
}
