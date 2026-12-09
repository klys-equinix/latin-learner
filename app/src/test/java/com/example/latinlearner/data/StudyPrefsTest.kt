package com.example.latinlearner.data

import org.junit.Assert.assertEquals
import org.junit.Test

class StudyPrefsTest {
    @Test
    fun clampKeepsValueInRange() {
        assertEquals(StudyPrefs.MIN_NEW_PER_DAY, clampNewPerDay(-5))
        assertEquals(0, clampNewPerDay(0))
        assertEquals(20, clampNewPerDay(20))
        assertEquals(StudyPrefs.MAX_NEW_PER_DAY, clampNewPerDay(1_000))
    }
}
