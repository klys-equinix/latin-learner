package com.example.latinlearner.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = ArtCraftColors.Accent,
    onPrimary = Color.White,
    primaryContainer = ArtCraftColors.Accent.copy(alpha = 0.12f),
    onPrimaryContainer = ArtCraftColors.AccentInkLight,
    secondary = ArtCraftColors.LightInk,
    onSecondary = ArtCraftColors.LightBackground,
    secondaryContainer = ArtCraftColors.LightBackgroundSunken,
    onSecondaryContainer = ArtCraftColors.LightInk,
    tertiary = ArtCraftColors.AccentInkLight,
    onTertiary = Color.White,
    tertiaryContainer = ArtCraftColors.Accent.copy(alpha = 0.08f),
    onTertiaryContainer = ArtCraftColors.AccentInkLight,
    background = ArtCraftColors.LightBackground,
    onBackground = ArtCraftColors.LightInk,
    surface = ArtCraftColors.LightBackgroundRaised,
    onSurface = ArtCraftColors.LightInk,
    surfaceVariant = ArtCraftColors.LightBackgroundSunken,
    onSurfaceVariant = ArtCraftColors.LightMuted,
    surfaceTint = ArtCraftColors.Accent,
    inverseSurface = ArtCraftColors.LightInk,
    inverseOnSurface = ArtCraftColors.LightBackground,
    error = ArtCraftColors.Danger,
    onError = Color.White,
    errorContainer = ArtCraftColors.Danger.copy(alpha = 0.12f),
    onErrorContainer = ArtCraftColors.Danger,
    outline = ArtCraftColors.LightLine,
    outlineVariant = ArtCraftColors.LightLineStrong,
    scrim = ArtCraftColors.LightInk.copy(alpha = 0.4f),
)

private val DarkColorScheme = darkColorScheme(
    primary = ArtCraftColors.Accent,
    onPrimary = Color.White,
    primaryContainer = ArtCraftColors.Accent.copy(alpha = 0.16f),
    onPrimaryContainer = ArtCraftColors.AccentInkDark,
    secondary = ArtCraftColors.DarkInk,
    onSecondary = ArtCraftColors.DarkBackground,
    secondaryContainer = ArtCraftColors.DarkBackgroundSunken,
    onSecondaryContainer = ArtCraftColors.DarkInk,
    tertiary = ArtCraftColors.AccentInkDark,
    onTertiary = ArtCraftColors.DarkBackground,
    tertiaryContainer = ArtCraftColors.Accent.copy(alpha = 0.12f),
    onTertiaryContainer = ArtCraftColors.AccentInkDark,
    background = ArtCraftColors.DarkBackground,
    onBackground = ArtCraftColors.DarkInk,
    surface = ArtCraftColors.DarkBackgroundRaised,
    onSurface = ArtCraftColors.DarkInk,
    surfaceVariant = ArtCraftColors.DarkBackgroundSunken,
    onSurfaceVariant = ArtCraftColors.DarkMuted,
    surfaceTint = ArtCraftColors.Accent,
    inverseSurface = ArtCraftColors.DarkInk,
    inverseOnSurface = ArtCraftColors.DarkBackground,
    error = ArtCraftColors.Danger,
    onError = ArtCraftColors.DarkBackground,
    errorContainer = ArtCraftColors.Danger.copy(alpha = 0.16f),
    onErrorContainer = ArtCraftColors.Danger,
    outline = ArtCraftColors.DarkLine,
    outlineVariant = ArtCraftColors.DarkLineStrong,
    scrim = Color.Black.copy(alpha = 0.6f),
)

/** ArtCraft shape scale: subtle rounded corners, matching the reference site. */
private val ArtCraftShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

/**
 * ArtCraft theme for the Latin Learner app.
 * Mirrors the design language of getartcraft.com: warm neutrals,
 * electric blue accent, monospace HUD labels, subtle borders.
 * Defaults to light theme; pass darkTheme = true for dark.
 */
@Composable
fun ArtCraftTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = ArtCraftTypography.toMaterialTypography(),
        shapes = ArtCraftShapes,
        content = content,
    )
}

/** Returns true if the current MaterialTheme color scheme is dark (by background luminance). */
@Composable
private fun isDarkThemeActive(): Boolean {
    val bg = MaterialTheme.colorScheme.background
    val luminance = 0.2126f * bg.red + 0.7152f * bg.green + 0.0722f * bg.blue
    return luminance < 0.5f
}

/** Extra semantic colors not covered by Material3 color roles. */
object ArtCraftExtraColors {
    val lineStrong: Color
        @Composable get() = if (isDarkThemeActive()) {
            ArtCraftColors.DarkLineStrong
        } else {
            ArtCraftColors.LightLineStrong
        }

    val faint: Color
        @Composable get() = if (isDarkThemeActive()) {
            ArtCraftColors.DarkFaint
        } else {
            ArtCraftColors.LightFaint
        }

    val muted: Color
        @Composable get() = if (isDarkThemeActive()) {
            ArtCraftColors.DarkMuted
        } else {
            ArtCraftColors.LightMuted
        }

    val backgroundSunken: Color
        @Composable get() = if (isDarkThemeActive()) {
            ArtCraftColors.DarkBackgroundSunken
        } else {
            ArtCraftColors.LightBackgroundSunken
        }

    val accentInk: Color
        @Composable get() = if (isDarkThemeActive()) {
            ArtCraftColors.AccentInkDark
        } else {
            ArtCraftColors.AccentInkLight
        }
}
