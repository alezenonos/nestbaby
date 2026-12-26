package com.alezenonos.nestbaby.ui.theme

import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** The colours of the look on show. */
internal val LocalPalette = staticCompositionLocalOf<Palette> { LightPalette }

/** Main text colour. */
internal val Ink: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalPalette.current.ink

/** Secondary text colour. */
internal val Muted: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalPalette.current.muted

/** Card borders and dividers. */
internal val Line: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalPalette.current.line

/** The background of cards and the tab bar. */
internal val CardFill: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalPalette.current.card

/** Filled buttons, the + button and the running feed. */
internal val Teal: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalPalette.current.teal

/** Words and icons on [Teal]. */
internal val OnTeal: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalPalette.current.onTeal

/** Links. */
internal val Accent: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalPalette.current.accent

/** Words on a [Tint]'s strong fill. */
internal val OnStrong: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalPalette.current.onStrong

/** Feeds. */
internal val FeedTint: Tint
    @Composable
    @ReadOnlyComposable
    get() = LocalPalette.current.feed

/** Nappies. */
internal val NappyTint: Tint
    @Composable
    @ReadOnlyComposable
    get() = LocalPalette.current.nappy

/** Health: medicine, temperature, vaccines. */
internal val HealthTint: Tint
    @Composable
    @ReadOnlyComposable
    get() = LocalPalette.current.health

/** Memories, and the other parent's badge. */
internal val MemoryTint: Tint
    @Composable
    @ReadOnlyComposable
    get() = LocalPalette.current.memory

/** The colours of a filled button: [Teal], which in the dark look is dimmer than the accent Material would use. */
@Composable
internal fun tealButton(): ButtonColors = ButtonDefaults.buttonColors(containerColor = Teal, contentColor = OnTeal)

private val LightColors =
    with(LightPalette) {
        lightColorScheme(
            primary = accent,
            onPrimary = onTeal,
            primaryContainer = feed.background,
            onPrimaryContainer = feed.foreground,
            inversePrimary = feed.background,
            secondaryContainer = feed.background,
            onSecondaryContainer = feed.foreground,
            background = paper,
            onBackground = ink,
            surface = paper,
            onSurface = ink,
            onSurfaceVariant = muted,
            surfaceContainer = card,
            outline = line,
            outlineVariant = line,
        )
    }

// Every surface is set: Material's own dark greys are cold next to the warm paper.
private val DarkColors =
    with(DarkPalette) {
        darkColorScheme(
            primary = accent,
            onPrimary = paper,
            primaryContainer = teal,
            onPrimaryContainer = onTeal,
            inversePrimary = accent,
            secondaryContainer = feed.background,
            onSecondaryContainer = feed.foreground,
            secondary = accent,
            onSecondary = paper,
            tertiary = memory.foreground,
            onTertiary = paper,
            tertiaryContainer = memory.background,
            onTertiaryContainer = memory.foreground,
            background = paper,
            onBackground = ink,
            surface = paper,
            onSurface = ink,
            surfaceVariant = line,
            onSurfaceVariant = muted,
            surfaceTint = accent,
            inverseSurface = line,
            inverseOnSurface = ink,
            error = health.foreground,
            onError = paper,
            errorContainer = health.background,
            onErrorContainer = health.foreground,
            surfaceBright = line,
            surfaceDim = paper,
            surfaceContainerLowest = paper,
            surfaceContainerLow = paper,
            surfaceContainer = card,
            surfaceContainerHigh = card,
            surfaceContainerHighest = line,
            outline = edge,
            outlineVariant = line,
        )
    }

/** The app's Material 3 theme: the warm light palette of the designs, or its dim one when [dark]. */
@Composable
fun NestBabyTheme(
    dark: Boolean = false,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalPalette provides if (dark) DarkPalette else LightPalette) {
        MaterialTheme(colorScheme = if (dark) DarkColors else LightColors, content = content)
    }
}
