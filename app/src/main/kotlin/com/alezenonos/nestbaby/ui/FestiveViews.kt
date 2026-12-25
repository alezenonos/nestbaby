package com.alezenonos.nestbaby.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.logbook.Easter
import com.alezenonos.nestbaby.logbook.Festive
import com.alezenonos.nestbaby.logbook.FestiveChoice
import com.alezenonos.nestbaby.logbook.FestiveSwitches
import com.alezenonos.nestbaby.logbook.festiveOffers
import com.alezenonos.nestbaby.ui.theme.MemoryTint
import com.alezenonos.nestbaby.ui.theme.Muted
import com.alezenonos.nestbaby.ui.theme.Tint
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** The colours of a memory with this touch. */
internal val Festive.tint: Tint
    get() =
        when (this) {
            Festive.BIRTHDAY -> Tint(Color(0xFFF1ECFA), MemoryTint.foreground)
            Festive.CHRISTMAS -> Tint(Color(0xFFEEF3EC), Color(0xFF24574A))
            Festive.EASTER -> Tint(Color(0xFFFBEEE8), Color(0xFF96281B))
            Festive.SUMMER -> Tint(Color(0xFFE6F3F6), Color(0xFF1D5C70))
        }

/**
 * A memory's festive touch on its form: [chosen] is None (null) until the parent taps another, [suggested] the one
 * for the memory's date. The rest show after "More…".
 */
@Composable
internal fun FestiveField(
    chosen: Festive?,
    suggested: Festive?,
    onChoose: (Festive?) -> Unit,
) {
    var all by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SectionLabel("Festive touch")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            festiveOffers(chosen, suggested, all).forEach { touch ->
                val colours =
                    touch?.tint?.let {
                        FilterChipDefaults.filterChipColors(
                            containerColor = it.background,
                            labelColor = it.foreground,
                            selectedContainerColor = it.foreground,
                            selectedLabelColor = Color.White,
                        )
                    } ?: FilterChipDefaults.filterChipColors()
                FilterChip(
                    selected = touch == chosen,
                    onClick = { onChoose(touch) },
                    label = { Text(touch?.label ?: "None", fontSize = 15.sp) },
                    colors = colours,
                )
            }
            if (!all) {
                FilterChip(selected = false, onClick = { all = true }, label = { Text("More…", fontSize = 15.sp) })
            }
        }
        if (suggested != null && chosen == null) {
            Text("Suggested for this date. Skip it and nothing is added.", fontSize = 13.sp, color = Muted)
        }
    }
}

/** Which touches the memory form suggests; for parents only, as memories are. */
@Composable
internal fun FestiveGroup(family: FamilyTab?) {
    val switches =
        family
            ?.takeUnless { it.view.isGuest }
            ?.open
            ?.baby
            ?.festive ?: return
    Group("Festive touches on memories") { FestiveRows(family.view.festive, switches) }
}

/** The rows of the Family tab that say which touches the memory form suggests. */
@Composable
internal fun FestiveRows(
    choice: FestiveChoice,
    switches: FestiveSwitches,
) {
    Festive.entries.forEach { touch ->
        val on = touch !in choice.off
        val detail = if (on) "Suggested around the date" else "Never suggested, still there to pick"
        SwitchRow(touch.label, detail, on) { switches.turn(touch, it) }
        if (touch == Festive.EASTER && on) {
            Column(
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text("Which Easter", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                val easters = listOf<Easter?>(null) + Easter.entries
                Choices(easters.map { it to (it?.label ?: "Both") }, choice.easter, switches::keep)
            }
        }
    }
}

/** The decoration of [touch] along the top of a memory, never over its photo. */
@Composable
internal fun FestiveBand(
    touch: Festive,
    modifier: Modifier,
) = Canvas(modifier) {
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
