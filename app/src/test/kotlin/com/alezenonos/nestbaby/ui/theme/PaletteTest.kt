package com.alezenonos.nestbaby.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

// The design guide's rule 2: text contrast is at least 4.5:1 against its background, in light and dark themes.
class PaletteTest {
    private fun contrast(
        one: Color,
        other: Color,
    ): Float {
        val (dim, bright) = listOf(one.luminance(), other.luminance()).sorted()
        return (bright + 0.05f) / (dim + 0.05f)
    }

    private fun texts(palette: Palette) =
        with(palette) {
            listOf(paper, card).flatMap { ground -> listOf(ink, muted, accent).map { it to ground } } +
                (onTeal to teal) +
                (listOf(feed, nappy, health, memory) + festive).flatMap {
                    listOf(it.foreground to it.background, onStrong to it.strong)
                }
        }

    private fun assertReadable(palette: Palette) =
        texts(palette).forEach { (text, ground) ->
            val ratio = contrast(text, ground)
            assertTrue(ratio >= 4.5f, "$text on $ground is $ratio:1")
        }

    @Test
    fun `text can be read in the light look`() = assertReadable(LightPalette)

    @Test
    fun `text can be read in the dark look`() = assertReadable(DarkPalette)

    @Test
    fun `nothing behind the text is bright in the dark look`() {
        with(DarkPalette) {
            val tints = listOf(feed, nappy, health, memory) + festive
            (listOf(paper, card, teal, line) + tints.flatMap { listOf(it.background, it.strong) })
                .forEach { assertTrue(it.luminance() < 0.1f, "$it is bright") }
        }
    }

    // The accessibility guidelines ask 3:1 of what shows a control, such as a field's border.
    @Test
    fun `fields and switches that are off can be seen in the dark look`() {
        assertTrue(contrast(DarkPalette.edge, DarkPalette.paper) >= 3f)
        assertTrue(contrast(DarkPalette.edge, DarkPalette.card) >= 3f)
    }
}
