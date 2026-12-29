package com.example.latinlearner.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

class ArtCraftColorsTest {

    @Test
    fun lightBackground_isWarmOffWhite() {
        assertEquals(0xFFF2F1EE.toInt(), ArtCraftColors.LightBackground.toArgb())
    }

    @Test
    fun darkBackground_isNearBlack() {
        assertEquals(0xFF121316.toInt(), ArtCraftColors.DarkBackground.toArgb())
    }

    @Test
    fun accent_isElectricBlue() {
        assertEquals(0xFF2D81FF.toInt(), ArtCraftColors.Accent.toArgb())
    }

    @Test
    fun lightInk_isNearBlack() {
        assertEquals(0xFF101014.toInt(), ArtCraftColors.LightInk.toArgb())
    }

    @Test
    fun darkInk_isWarmWhite() {
        assertEquals(0xFFF2F1EE.toInt(), ArtCraftColors.DarkInk.toArgb())
    }

    @Test
    fun danger_isCoralRed() {
        assertEquals(0xFFFF6259.toInt(), ArtCraftColors.Danger.toArgb())
    }

    @Test
    fun lightMuted_hasCorrectAlpha() {
        val alpha = ArtCraftColors.LightMuted.alpha
        assertTrue("Muted alpha should be ~0.62", alpha > 0.55f && alpha < 0.70f)
    }

    @Test
    fun darkMuted_hasCorrectAlpha() {
        val alpha = ArtCraftColors.DarkMuted.alpha
        assertTrue("Muted alpha should be ~0.60", alpha > 0.55f && alpha < 0.65f)
    }

    @Test
    fun lightLine_hasCorrectAlpha() {
        val alpha = ArtCraftColors.LightLine.alpha
        assertTrue("Line alpha should be ~0.16", alpha > 0.12f && alpha < 0.20f)
    }

    @Test
    fun darkLine_hasCorrectAlpha() {
        val alpha = ArtCraftColors.DarkLine.alpha
        assertTrue("Line alpha should be ~0.15", alpha > 0.12f && alpha < 0.18f)
    }

    @Test
    fun accentInkLight_isDarkerBlue() {
        assertEquals(0xFF1659C4.toInt(), ArtCraftColors.AccentInkLight.toArgb())
    }

    @Test
    fun accentInkDark_isLighterBlue() {
        assertEquals(0xFF74AAFF.toInt(), ArtCraftColors.AccentInkDark.toArgb())
    }

    @Test
    fun lightBackgroundSunken_isDarkerThanBackground() {
        val bg = ArtCraftColors.LightBackground
        val sunken = ArtCraftColors.LightBackgroundSunken
        // Sunken should be darker (lower luminance)
        assertTrue(sunken.red < bg.red || sunken.green < bg.green || sunken.blue < bg.blue)
    }

    @Test
    fun darkBackgroundSunken_isDarkerThanBackground() {
        val bg = ArtCraftColors.DarkBackground
        val sunken = ArtCraftColors.DarkBackgroundSunken
        assertTrue(sunken.red < bg.red && sunken.green < bg.green && sunken.blue < bg.blue)
    }
}
