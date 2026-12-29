package com.example.latinlearner.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

class ArtCraftTypographyTest {

    @Test
    fun hudLabel_usesMonospace() {
        assertEquals(FontFamily.Monospace, ArtCraftTypography.hudLabel.fontFamily)
    }

    @Test
    fun hudLabel_hasWideLetterSpacing() {
        val letterSpacing = ArtCraftTypography.hudLabel.letterSpacing
        assertTrue("HUD label should have wide letter spacing", letterSpacing.value >= 1.5f)
    }

    @Test
    fun hudLabel_isSmall() {
        assertTrue("HUD label should be 11sp or smaller", ArtCraftTypography.hudLabel.fontSize.value <= 11f)
    }

    @Test
    fun labelMedium_usesSansSerif() {
        assertEquals(FontFamily.SansSerif, ArtCraftTypography.labelMedium.fontFamily)
    }

    @Test
    fun labelSmall_usesSansSerif() {
        assertEquals(FontFamily.SansSerif, ArtCraftTypography.labelSmall.fontFamily)
    }

    @Test
    fun serifBody_usesSerif() {
        assertEquals(FontFamily.Serif, ArtCraftTypography.serifBody.fontFamily)
    }

    @Test
    fun serifTitle_usesSerif() {
        assertEquals(FontFamily.Serif, ArtCraftTypography.serifTitle.fontFamily)
    }

    @Test
    fun bodyLarge_usesSansSerif() {
        assertEquals(FontFamily.SansSerif, ArtCraftTypography.bodyLarge.fontFamily)
    }

    @Test
    fun displayLarge_isBold() {
        assertEquals(FontWeight.Bold, ArtCraftTypography.displayLarge.fontWeight)
    }

    @Test
    fun displayLarge_hasNegativeLetterSpacing() {
        assertTrue(
            "Display large should have tight letter spacing",
            ArtCraftTypography.displayLarge.letterSpacing.value < 0f,
        )
    }

    @Test
    fun toMaterialTypography_mapsAllStyles() {
        val typography = ArtCraftTypography.toMaterialTypography()
        assertEquals(ArtCraftTypography.displayLarge, typography.displayLarge)
        assertEquals(ArtCraftTypography.headlineMedium, typography.headlineMedium)
        assertEquals(ArtCraftTypography.titleMedium, typography.titleMedium)
        assertEquals(ArtCraftTypography.bodyLarge, typography.bodyLarge)
        assertEquals(ArtCraftTypography.bodyMedium, typography.bodyMedium)
        assertEquals(ArtCraftTypography.labelLarge, typography.labelLarge)
        assertEquals(ArtCraftTypography.labelMedium, typography.labelMedium)
        assertEquals(ArtCraftTypography.labelSmall, typography.labelSmall)
    }
}
