package com.alezenonos.nestbaby.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.alezenonos.nestbaby.logbook.stepAmount

private val quickAmounts = listOf(60, 90, 120)

/** The amount in a bottle, with a stepper and quick picks. It held [before] when it is being edited. */
@Composable
internal fun BottleAmount(
    millilitres: Int,
    before: Int?,
    onAmount: (Int) -> Unit,
) {
    SectionLabel("Amount")
    val unrecorded = millilitres == 0 && before == 0
    Stepper(if (unrecorded) "Not recorded" else "$millilitres ml") { up -> onAmount(stepAmount(millilitres, up)) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        quickAmounts.forEach { ml -> OutlinedButton(onClick = { onAmount(ml) }) { Text("$ml ml") } }
    }
}

/** Whether a bottle can be saved: one brought in without an amount, 0 [before], may stay that way. */
internal fun isBottleAmount(
    millilitres: Int,
    before: Int?,
): Boolean = millilitres > 0 || before == 0
