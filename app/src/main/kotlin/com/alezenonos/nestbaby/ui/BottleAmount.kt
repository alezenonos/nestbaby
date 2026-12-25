package com.alezenonos.nestbaby.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.logbook.MAX_BOTTLE_ML
import com.alezenonos.nestbaby.logbook.stepAmount
import com.alezenonos.nestbaby.ui.theme.Ink
import com.alezenonos.nestbaby.ui.theme.Muted

/** The amount in a bottle: typed, stepped or one of the [quick] picks. It held [before] when it is being edited. */
@Composable
internal fun BottleAmount(
    millilitres: Int,
    before: Int?,
    quick: List<Int>,
    onAmount: (Int) -> Unit,
) {
    // A tap on a button ends the typing, so the field shows the button's amount.
    val focus = LocalFocusManager.current
    val pick = { ml: Int ->
        focus.clearFocus()
        onAmount(ml)
    }
    SectionLabel("Amount")
    Stepper({ up -> pick(stepAmount(millilitres, up)) }) {
        val unrecorded = millilitres == 0 && before == 0
        TypedAmount(millilitres, unrecorded, Modifier.weight(1f), onAmount)
    }
    if (millilitres > MAX_BOTTLE_ML && millilitres != before) {
        Text("The largest bottle is $MAX_BOTTLE_ML ml", color = MaterialTheme.colorScheme.error, fontSize = 14.sp)
    }
    // At the largest font the last one goes on the next line, instead of breaking inside its number.
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        quick.forEach { ml -> OutlinedButton(onClick = { pick(ml) }) { Text("$ml ml") } }
    }
}

/**
 * The amount as a number to type over: tapped, it empties and shows the amount it had in grey, which stays
 * until something is typed.
 */
@Composable
private fun TypedAmount(
    millilitres: Int,
    unrecorded: Boolean,
    modifier: Modifier,
    onAmount: (Int) -> Unit,
) {
    val focus = LocalFocusManager.current
    // What has been typed since the field was tapped; null when it isn't being typed in.
    var typed by remember { mutableStateOf<String?>(null) }
    var had by remember { mutableIntStateOf(millilitres) }
    val style = TextStyle(color = Ink, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold)
    val shown = typed ?: if (unrecorded) "" else "$millilitres"
    val nothing = unrecorded && shown.isEmpty()
    BasicTextField(
        value = shown,
        onValueChange = { text ->
            val digits = bottleDigits(text)
            typed = digits
            onAmount(digits.toIntOrNull() ?: had)
        },
        modifier =
            modifier
                .onFocusChanged {
                    if (it.isFocused && typed == null) had = millilitres
                    typed = if (it.isFocused) typed.orEmpty() else null
                }.semantics { contentDescription = "Amount in millilitres" },
        textStyle = style.copy(textAlign = TextAlign.Center),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
        singleLine = true,
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
    ) { field ->
        Card {
            Row(Modifier.padding(vertical = 8.dp), Arrangement.Center, Alignment.CenterVertically) {
                Box(Modifier.width(IntrinsicSize.Max), contentAlignment = Alignment.Center) {
                    if (shown.isEmpty()) {
                        // The words are longer than any amount, so smaller, to fit beside the buttons.
                        val size = if (nothing) 20.sp else style.fontSize
                        Text(if (nothing) "Not recorded" else "$had", style = style, fontSize = size, color = Muted)
                    }
                    field()
                }
                if (!nothing) Text(" ml", style = style)
            }
        }
    }
}

/** What an amount typed as [text] keeps: up to three digits, enough for any bottle. */
internal fun bottleDigits(text: String): String = text.filter { it in '0'..'9' }.take(MAX_DIGITS)

private const val MAX_DIGITS = 3

/** Whether a bottle can be saved: one brought in without an amount, 0 [before], or a very large one may stay so. */
internal fun isBottleAmount(
    millilitres: Int,
    before: Int?,
): Boolean = millilitres in 1..MAX_BOTTLE_ML || millilitres == before
