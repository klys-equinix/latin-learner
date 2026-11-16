package com.example.latinlearner.text

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TokenizerTest {
    @Test
    fun offsetsPointIntoSource() {
        val s = "In diebus Herodis,"
        val tokens = tokenize(s)
        assertEquals(listOf("In", "diebus", "Herodis"), tokens.map { it.text })
        tokens.forEach { assertEquals(it.text, s.substring(it.start, it.end)) }
        assertEquals(3, tokens[1].start)
        assertEquals(9, tokens[1].end)
    }

    @Test
    fun keyIsLowercase() {
        assertEquals("quoniam", tokenize("Quoniam")[0].key)
    }

    @Test
    fun punctuationAndDigitsSkipped() {
        val tokens = tokenize("et, dixit: «ave» 12; sacerdos.")
        assertEquals(listOf("et", "dixit", "ave", "sacerdos"), tokens.map { it.text })
    }

    @Test
    fun ligaturesAreWordChars() {
        assertEquals(listOf("Iudaeæ", "cœlum"), tokenize("Iudaeæ, cœlum").map { it.text })
    }

    @Test
    fun emptyInput() {
        assertTrue(tokenize("").isEmpty())
    }
}
