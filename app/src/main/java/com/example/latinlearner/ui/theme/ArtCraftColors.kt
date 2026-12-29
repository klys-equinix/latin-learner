package com.example.latinlearner.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * ArtCraft design system colors, extracted from getartcraft.com.
 * Light theme uses a warm off-white paper feel; dark theme uses near-black.
 * Both share the same electric blue accent.
 */
object ArtCraftColors {
    // Light theme
    val LightBackground = Color(0xFFF2F1EE)
    val LightBackgroundRaised = Color(0xFFFAF9F7)
    val LightBackgroundSunken = Color(0xFFE9E8E4)
    val LightInk = Color(0xFF101014)
    val LightInkStrong = Color(0xFF000000)
    val LightMuted = Color(0xFF101014).copy(alpha = 0.62f)
    val LightFaint = Color(0xFF101014).copy(alpha = 0.42f)
    val LightLine = Color(0xFF101014).copy(alpha = 0.16f)
    val LightLineStrong = Color(0xFF101014).copy(alpha = 0.40f)

    // Dark theme
    val DarkBackground = Color(0xFF121316)
    val DarkBackgroundRaised = Color(0xFF101014)
    val DarkBackgroundSunken = Color(0xFF060607)
    val DarkInk = Color(0xFFF2F1EE)
    val DarkInkStrong = Color(0xFFFFFFFF)
    val DarkMuted = Color(0xFFF2F1EE).copy(alpha = 0.60f)
    val DarkFaint = Color(0xFFF2F1EE).copy(alpha = 0.38f)
    val DarkLine = Color(0xFFF2F1EE).copy(alpha = 0.15f)
    val DarkLineStrong = Color(0xFFF2F1EE).copy(alpha = 0.40f)

    // Shared accent
    val Accent = Color(0xFF2D81FF)
    val AccentInkLight = Color(0xFF1659C4)
    val AccentInkDark = Color(0xFF74AAFF)
    val Danger = Color(0xFFFF6259)

    // Semantic aliases for clarity in theme mapping
    val AccentBlue = Accent
    val ErrorRed = Danger
}
