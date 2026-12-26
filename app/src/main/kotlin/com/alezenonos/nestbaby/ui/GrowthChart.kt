package com.alezenonos.nestbaby.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.logbook.DAYS_PER_MONTH
import com.alezenonos.nestbaby.logbook.GrowthCurve
import com.alezenonos.nestbaby.logbook.GrowthMeasure
import com.alezenonos.nestbaby.logbook.GrowthPoint
import com.alezenonos.nestbaby.logbook.ageAxisMonths
import com.alezenonos.nestbaby.logbook.axisSteps
import com.alezenonos.nestbaby.logbook.within
import com.alezenonos.nestbaby.ui.theme.LocalPalette
import com.alezenonos.nestbaby.ui.theme.Palette

private const val MIDDLE = 50
private val named = setOf(3, MIDDLE, 97)

/** The chart's colours and words in the app's [look]. */
private class ChartLook(
    val look: Palette,
) {
    val axisText = TextStyle(fontSize = 12.sp, color = look.muted)
    val curve = look.muted.copy(alpha = 0.55f)
    val valueText = TextStyle(fontSize = 13.sp, color = look.ink, fontWeight = FontWeight.Bold)
}

/**
 * [points] (at least one, oldest first) of [measure] as a line over the baby's age, the newest value named,
 * over the published [curves] when there are any. [ages] says what the age is counted from.
 */
@Composable
internal fun GrowthChart(
    measure: GrowthMeasure,
    points: List<GrowthPoint>,
    curves: List<GrowthCurve> = emptyList(),
    ages: String = "Age in months",
) {
    val text = rememberTextMeasurer()
    val look = LocalPalette.current
    val chart = remember(look) { ChartLook(look) }
    val months = ageAxisMonths(points.last().ageDays)
    val drawn = curves.within(months.last() * DAYS_PER_MONTH)
    val values = (points + drawn.flatMap { it.points }).map { it.value }
    val steps = axisSteps(values.min(), values.max(), measure.axisStep)
    val summary = "${measure.label} by age, latest ${measure.text(points.last().value)}"
    Column(modifier = Modifier.padding(14.dp)) {
        Text("${measure.label}, ${measure.unit}", style = chart.axisText)
        Canvas(Modifier.fillMaxWidth().height(230.dp).semantics { contentDescription = summary }) {
            val labels = steps.map { text.measure(measure.number(it), chart.axisText) }
            val left = labels.maxOf { it.size.width } + 8.dp.toPx()
            val bottom = size.height - labels.first().size.height - 6.dp.toPx()
            val right = if (drawn.isEmpty()) 10.dp else 24.dp
            val plot = Plot(Rect(left, 24.dp.toPx(), size.width - right.toPx(), bottom), steps, months, chart)
            steps.zip(labels).forEach { (step, label) ->
                val y = plot.y(step)
                drawLine(look.line, Offset(plot.area.left, y), Offset(plot.area.right, y), 1.dp.toPx())
                drawText(label, topLeft = Offset(0f, y - label.size.height / 2))
            }
            months.forEach { month ->
                val label = text.measure("$month", chart.axisText)
                val x = plot.x(month * DAYS_PER_MONTH) - label.size.width / 2
                drawText(label, topLeft = Offset(x, size.height - label.size.height))
            }
            drawn.forEach { drawCurve(text, it, plot) }
            drawPoints(points.map(plot::at), look)
            drawLatest(text, measure.text(points.last().value), plot, points.last())
        }
        Text(ages, style = chart.axisText, modifier = Modifier.padding(top = 4.dp))
    }
}

/** Where ages and values fall inside [area], between the first and last marks of the two axes. */
private class Plot(
    val area: Rect,
    private val steps: List<Int>,
    private val months: List<Int>,
    val chart: ChartLook,
) {
    fun x(days: Double): Float = area.left + area.width * (days / (months.last() * DAYS_PER_MONTH)).toFloat()

    fun at(point: GrowthPoint) = Offset(x(point.ageDays.toDouble()), y(point.value))

    fun y(value: Int): Float {
        val span = (steps.last() - steps.first()).toFloat()
        return area.bottom - area.height * (value - steps.first()) / span
    }
}

/** A published curve; the outer two and the middle one are numbered at their end. */
private fun DrawScope.drawCurve(
    text: TextMeasurer,
    curve: GrowthCurve,
    plot: Plot,
) {
    val at = curve.points.map(plot::at)
    val path = Path().apply { at.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) } }
    val area = plot.area
    val width = if (curve.percentile == MIDDLE) 2.dp else 1.dp
    clipRect(area.left, area.top, area.right, area.bottom) {
        drawPath(path, plot.chart.curve, style = Stroke(width.toPx()))
    }
    if (curve.percentile !in named) return
    val label = text.measure("${curve.percentile}", plot.chart.axisText)
    val x = minOf(at.last().x, area.right) + 4.dp.toPx()
    drawText(label, topLeft = Offset(x, at.last().y - label.size.height / 2))
}

private fun DrawScope.drawPoints(
    at: List<Offset>,
    look: Palette,
) {
    at.zip(at.drop(1)).forEach { (from, to) -> drawLine(look.accent, from, to, 2.dp.toPx(), StrokeCap.Round) }
    at.forEach {
        drawCircle(look.card, 6.dp.toPx(), it)
        drawCircle(look.accent, 4.dp.toPx(), it)
    }
}

/** The newest value above its point, kept inside the chart's width. */
private fun DrawScope.drawLatest(
    text: TextMeasurer,
    value: String,
    plot: Plot,
    latest: GrowthPoint,
) {
    val label = text.measure(value, plot.chart.valueText)
    val x = plot.x(latest.ageDays.toDouble()) - label.size.width / 2
    val y = plot.y(latest.value) - label.size.height - 8.dp.toPx()
    val at = Offset(x.coerceIn(plot.area.left, size.width - label.size.width), y)
    // Clears the grid line the name may sit on.
    drawRect(plot.chart.look.card, at, Size(label.size.width.toFloat(), label.size.height.toFloat()))
    drawText(label, topLeft = at)
}
