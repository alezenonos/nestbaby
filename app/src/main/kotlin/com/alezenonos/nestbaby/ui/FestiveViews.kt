package com.alezenonos.nestbaby.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.logbook.Easter
import com.alezenonos.nestbaby.logbook.Festive
import com.alezenonos.nestbaby.logbook.FestiveChoice
import com.alezenonos.nestbaby.logbook.FestiveSwitches
import com.alezenonos.nestbaby.logbook.festiveOffers
import com.alezenonos.nestbaby.ui.theme.LocalPalette
import com.alezenonos.nestbaby.ui.theme.Muted
import com.alezenonos.nestbaby.ui.theme.OnStrong
import com.alezenonos.nestbaby.ui.theme.Palette
import com.alezenonos.nestbaby.ui.theme.Tint

/** The colours of a memory with this touch in this look. */
internal fun Palette.tint(touch: Festive): Tint =
    when (touch) {
        Festive.BIRTHDAY -> birthday
        Festive.CHRISTMAS -> christmas
        Festive.EASTER -> easter
        Festive.SUMMER -> summer
    }

/** The colours of a memory with this touch. */
internal val Festive.tint: Tint
    @Composable
    @ReadOnlyComposable
    get() = LocalPalette.current.tint(this)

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
                            selectedContainerColor = it.strong,
                            selectedLabelColor = OnStrong,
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
