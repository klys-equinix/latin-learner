package com.example.latinlearner.text

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IdiomMatchTest {
    private data class S(val name: String, val start: Int, val end: Int)

    private fun find(list: List<S>, offset: Int) = findIdiom(list, offset, { it.start }, { it.end })

    @Test
    fun insideSpan() {
        assertEquals("a", find(listOf(S("a", 3, 10)), 3)?.name)
        assertEquals("a", find(listOf(S("a", 3, 10)), 9)?.name)
    }

    @Test
    fun endIsExclusive() {
        assertNull(find(listOf(S("a", 3, 10)), 10))
        assertNull(find(listOf(S("a", 3, 10)), 2))
    }

    @Test
    fun shortestOverlappingWins() {
        val list = listOf(S("long", 0, 30), S("short", 5, 12))
        assertEquals("short", find(list, 6)?.name)
        assertEquals("long", find(list, 20)?.name)
    }

    @Test
    fun emptyList() {
        assertNull(find(emptyList<S>(), 0))
    }
}
