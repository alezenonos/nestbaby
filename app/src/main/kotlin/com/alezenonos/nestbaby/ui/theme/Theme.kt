package com.alezenonos.nestbaby.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Warm paper background of every screen. */
val Paper = Color(0xFFFAF7F2)

/** Main text colour. */
val Ink = Color(0xFF1E2430)

/** Secondary text colour; keeps 4.5:1 contrast on [Paper] and white. */
val Muted = Color(0xFF5B6270)

/** Card borders and dividers. */
val Line = Color(0xFFE7E1D8)

/** The app's accent: buttons, the selected tab, the + button. */
val Teal = Color(0xFF2E6F6A)

/** A tinted background and its foreground, one pair per kind of entry. */
data class Tint(
    val background: Color,
    val foreground: Color,
)

/** Feeds. */
val FeedTint = Tint(Color(0xFFE3EFEE), Color(0xFF245B57))

/** Nappies. */
val NappyTint = Tint(Color(0xFFFCEFD9), Color(0xFF7A4F00))

/** Health: medicine, temperature, vaccines. */
val HealthTint = Tint(Color(0xFFFBE6E2), Color(0xFF9A3626))

/** Memories, and the other parent's badge. */
val MemoryTint = Tint(Color(0xFFECE7F6), Color(0xFF553A90))

private val Colors =
    lightColorScheme(
        primary = Teal,
        onPrimary = Color.White,
        primaryContainer = FeedTint.background,
        onPrimaryContainer = FeedTint.foreground,
        secondaryContainer = FeedTint.background,
        onSecondaryContainer = FeedTint.foreground,
        background = Paper,
        onBackground = Ink,
        surface = Paper,
        onSurface = Ink,
        onSurfaceVariant = Muted,
        surfaceContainer = Color.White,
        outline = Line,
        outlineVariant = Line,
    )

/** The app's Material 3 theme in the warm light palette of the designs. Dark theme comes later. */
@Composable
fun NestBabyTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, content = content)
}
