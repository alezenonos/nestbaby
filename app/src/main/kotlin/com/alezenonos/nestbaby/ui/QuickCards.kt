package com.alezenonos.nestbaby.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.R
import com.alezenonos.nestbaby.logbook.NappyKind
import com.alezenonos.nestbaby.logbook.Side
import com.alezenonos.nestbaby.quicklog.LogKind
import com.alezenonos.nestbaby.quicklog.bottleTitle
import com.alezenonos.nestbaby.quicklog.canTurnOff
import com.alezenonos.nestbaby.quicklog.lastLogged
import com.alezenonos.nestbaby.quicklog.nextBottle
import com.alezenonos.nestbaby.quicklog.nextSide
import com.alezenonos.nestbaby.quicklog.usualAmounts
import com.alezenonos.nestbaby.ui.theme.Muted
import com.alezenonos.nestbaby.ui.theme.Tint

/** A button of a quick card; the [strong] one stands out as the likely choice. */
private class Quick(
    val label: String,
    val strong: Boolean = false,
    val onClick: () -> Unit,
)

/**
 * The card of one [kind] logged often: what was last logged, and buttons that save at once. A kind without
 * such buttons, like a medicine, opens its form from anywhere on the card.
 */
@Composable
internal fun QuickCard(
    kind: LogKind,
    sheet: LogSheet,
    actions: SheetActions,
) {
    val look = kind.look
    val onForm = { actions.onForm(look.choice) }
    val buttons = quickButtons(kind, sheet, actions)
    val title = if (kind == LogKind.BOTTLE) bottleTitle(sheet.book.nextBottle(0, sheet.now)) else kind.label
    val modifier = Modifier.fillMaxWidth()
    Card(if (buttons.isEmpty()) modifier.clickable(onClickLabel = "Open", onClick = onForm) else modifier) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconTile(look.icon, look.tint)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    // A memory is kept apart from the log, so its card says nothing about the last one.
                    if (kind != LogKind.MEMORY) {
                        Text(sheet.book.lastLogged(kind, sheet.now), fontSize = 13.sp, color = Muted)
                    }
                }
                if (buttons.isNotEmpty()) {
                    val opens = "Open the ${kind.label.lowercase()} form"
                    TextButton(onClick = onForm, modifier = Modifier.semantics { contentDescription = opens }) {
                        Text("Other", fontSize = 15.sp, maxLines = 1, softWrap = false)
                    }
                }
            }
            if (buttons.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    buttons.forEach { QuickButton(it, look.tint, Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun quickButtons(
    kind: LogKind,
    sheet: LogSheet,
    actions: SheetActions,
): List<Quick> =
    when (kind) {
        LogKind.BOTTLE -> {
            val today = sheet.now.toLocalDate()
            val milk = sheet.book.nextBottle(0, sheet.now).milk
            remember(sheet.book, today) { sheet.book.usualAmounts(today, milk) }
                .map { Quick("$it ml") { actions.onBottle(it) } }
        }
        LogKind.NAPPY ->
            listOf(
                Quick("Wet") { actions.onNappy(NappyKind.WET) },
                Quick("Dirty") { actions.onNappy(NappyKind.DIRTY) },
                Quick("Both") { actions.onNappy(NappyKind.BOTH) },
            )
        LogKind.BREASTFEED ->
            if (sheet.feeding) {
                listOf(Quick("Open the timer", strong = true) { actions.onForm(LogChoice.TIMER) })
            } else {
                val next = sheet.book.nextSide()
                Side.entries.map { side ->
                    Quick(side.label.capitalised(), strong = side == next) { actions.onSide(side) }
                }
            }
        else -> emptyList()
    }

@Composable
private fun QuickButton(
    quick: Quick,
    tint: Tint,
    modifier: Modifier,
) {
    val colors =
        if (quick.strong) {
            ButtonDefaults.buttonColors(containerColor = tint.foreground, contentColor = Color.White)
        } else {
            ButtonDefaults.buttonColors(containerColor = tint.background, contentColor = tint.foreground)
        }
    Button(
        onClick = quick.onClick,
        modifier = modifier.heightIn(min = 52.dp),
        shape = RoundedCornerShape(14.dp),
        colors = colors,
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
    ) {
        Text(quick.label, fontWeight = FontWeight.Bold, maxLines = 1, autoSize = fitOnOneLine(16.sp))
    }
}

/** The list of what the + sheet offers, with a switch for each; the last one left on cannot be switched off. */
@Composable
internal fun ChooseKinds(
    sheet: LogSheet,
    onBack: () -> Unit,
    onTurn: (LogKind, Boolean) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_back), contentDescription = "Back") }
        Text("Choose what you log", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
    }
    Text(
        "Switch off what you don't track. It only hides the button on this phone. Past entries stay, and you " +
            "can switch it back on any time.",
        fontSize = 15.sp,
        color = Muted,
    )
    sheet.offered.forEach { kind ->
        val on = kind !in sheet.hidden
        KindSwitch(kind, on, enabled = !on || canTurnOff(kind, sheet.offered, sheet.hidden)) { onTurn(kind, it) }
    }
}

/** One kind and its switch: the whole row turns it on and off. */
@Composable
private fun KindSwitch(
    kind: LogKind,
    on: Boolean,
    enabled: Boolean,
    onTurn: (Boolean) -> Unit,
) {
    Card {
        Row(
            modifier =
                Modifier
                    .toggleable(on, enabled = enabled, role = Role.Switch, onValueChange = onTurn)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconTile(kind.look.icon, kind.look.tint)
            Text(
                if (kind == LogKind.BREASTFEED) "Breastfeed and feed timer" else kind.label,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            val colors = SwitchDefaults.colors(uncheckedThumbColor = Muted, uncheckedBorderColor = Muted)
            Switch(checked = on, onCheckedChange = null, enabled = enabled, colors = colors)
        }
    }
}
