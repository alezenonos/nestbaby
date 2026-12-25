package com.alezenonos.nestbaby.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import com.alezenonos.nestbaby.logbook.Festive
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** The decoration of [touch] along the top of a memory, never over its photo. */
@Composable
internal fun FestiveBand(
    touch: Festive,
    modifier: Modifier,
) = Canvas(modifier) { festive(touch) }

/** Fills this with the decoration of [touch]. */
internal fun DrawScope.festive(touch: Festive) {
    // Drawn on a strip of a set size, then grown to fill this one; what is left over at the sides is cut.
    val scale = maxOf(size.width / STRIP.width, size.height / STRIP.height)
    val left = (size.width - STRIP.width * scale) / 2
    val top = (size.height - STRIP.height * scale) / 2
    clipRect {
        withTransform({
            translate(left, top)
            scale(scale, scale, Offset.Zero)
        }) {
            when (touch) {
                Festive.BIRTHDAY -> bunting()
                Festive.CHRISTMAS -> lights()
                Festive.EASTER -> eggs()
                Festive.SUMMER -> sea()
            }
        }
    }
}

private val STRIP = Size(328f, 44f)

private fun DrawScope.line(
    path: String,
    colour: Color,
    width: Float,
) = drawPath(PathParser().parsePathString(path).toPath(), colour, style = Stroke(width, cap = StrokeCap.Round))

private fun DrawScope.shape(
    path: String,
    colour: Color,
) = drawPath(PathParser().parsePathString(path).toPath(), colour)

private fun DrawScope.oval(
    centre: Offset,
    radii: Size,
    colour: Color,
) = drawOval(colour, centre - Offset(radii.width, radii.height), Size(radii.width * 2, radii.height * 2))

private val RED = Color(0xFFB3261E)
private val CORAL = Color(0xFFD9694F)
private val GOLD = Color(0xFFF2B84B)
private val GREEN = Color(0xFF2E6F5C)
private val PURPLE = Color(0xFF8F77C4)
private val SHINE = Color(0x99FFFFFF)

/** Flags on a string. */
@Suppress("MagicNumber") // Places on the strip.
private fun DrawScope.bunting() {
    line("M0 6Q164 24 328 6", PURPLE, 2.5f)
    val colours = listOf(CORAL, GOLD, Color(0xFF2E6F6A), PURPLE)
    repeat(11) { i ->
        val x = 16 + i * 29.6f
        val across = (x - 164) / 164
        val y = 6 + 9 * (1 - across * across)
        shape("M${x - 10} ${y}h20l-10 21z", colours[i % colours.size])
    }
}

/** Coloured lights on a wire. */
@Suppress("MagicNumber") // Places on the strip.
private fun DrawScope.lights() {
    line("M0 12Q41 34 82 12T164 12T246 12T328 12", GREEN, 3f)
    val colours = listOf(Color(0xFFC8453B), Color(0xFFE3A72F), GREEN)
    repeat(12) { i ->
        val x = 14 + i * 27.3f
        val hang = ((x / 82) % 1 - 0.5f) * 2
        val up = if ((x / 82).toInt() % 2 == 0) 1 else -1
        val y = 12 + up * 11 * (1 - hang * hang)
        drawRect(Color(0xFF24574A), Offset(x - 2.5f, y), Size(5f, 5f))
        oval(Offset(x, y + 11), Size(5f, 7f), colours[i % colours.size])
    }
}

/** Red eggs on an olive branch. */
@Suppress("MagicNumber") // Places on the strip.
private fun DrawScope.eggs() {
    line("M0 30Q82 14 164 26T328 20", Color(0xFF6B7F3F), 3f)
    listOf(27, 23, 20, 20, 22, 25, 27, 26, 24, 22, 20).forEachIndexed { i, y ->
        val x = 16f + i * 30
        val side = if (i % 2 == 0) 1 else -1
        val leaf = Offset(x, y + side * 8f)
        rotate(40f * side, leaf) { oval(leaf, Size(4.5f, 10f), Color(0xFF8A9F56)) }
        if (i % 3 == 1) {
            oval(Offset(x + 14, y.toFloat()), Size(8f, 10.5f), RED)
            oval(Offset(x + 11, y - 4f), Size(1.8f, 3f), SHINE)
        }
    }
}

/** The sun, a boat and waves. */
@Suppress("MagicNumber") // Places on the strip.
private fun DrawScope.sea() {
    val sun = Offset(236f, 17f)
    drawCircle(GOLD, 11f, sun)
    repeat(8) { i ->
        val way = Offset(cos(i * PI / 4).toFloat(), sin(i * PI / 4).toFloat())
        drawLine(GOLD, sun + way * 15f, sun + way * 20f, 3f, StrokeCap.Round)
    }
    shape("M0 32q10.25 -9 20.5 0" + "t20.5 0".repeat(15) + "V44H0z", Color(0xFF4A9DB5))
    shape("M40 27h52l-9 11H50z", CORAL)
    shape("M65 25V5l20 20z", Color.White)
}
