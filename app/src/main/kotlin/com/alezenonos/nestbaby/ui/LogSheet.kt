package com.alezenonos.nestbaby.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.R
import com.alezenonos.nestbaby.ui.theme.FeedTint
import com.alezenonos.nestbaby.ui.theme.HealthTint
import com.alezenonos.nestbaby.ui.theme.Ink
import com.alezenonos.nestbaby.ui.theme.Line
import com.alezenonos.nestbaby.ui.theme.MemoryTint
import com.alezenonos.nestbaby.ui.theme.NappyTint
import com.alezenonos.nestbaby.ui.theme.Tint

private data class Kind(
    val label: String,
    @param:DrawableRes val icon: Int,
    val tint: Tint,
    val choice: LogChoice,
)

private val kinds =
    listOf(
        Kind("Breastfeed", R.drawable.ic_breastfeed, FeedTint, LogChoice.BREASTFEED),
        Kind("Bottle", R.drawable.ic_bottle, FeedTint, LogChoice.BOTTLE),
        Kind("Solids", R.drawable.ic_solids, FeedTint, LogChoice.SOLIDS),
        Kind("Nappy", R.drawable.ic_nappy, NappyTint, LogChoice.NAPPY),
        Kind("Medicine", R.drawable.ic_medicine, HealthTint, LogChoice.MEDICINE),
        Kind("Temperature", R.drawable.ic_thermometer, HealthTint, LogChoice.TEMPERATURE),
        Kind("Vaccine", R.drawable.ic_vaccine, HealthTint, LogChoice.VACCINE),
        Kind("Growth", R.drawable.ic_growth, HealthTint, LogChoice.GROWTH),
        Kind("Memory", R.drawable.ic_star, MemoryTint, LogChoice.MEMORY),
    )

private const val PER_ROW = 3

/**
 * The "What happened?" sheet: start a feed timer or pick what to log by hand. Without [memories] (a
 * guest) it does not offer a memory.
 */
@Composable
internal fun LogSheetContent(
    memories: Boolean = true,
    onPick: (LogChoice) -> Unit,
) {
    // Scrolls when the screen is shorter than the choices, as on a phone held sideways (#72).
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("What happened?", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
        Button(
            onClick = { onPick(LogChoice.TIMER) },
            modifier = Modifier.fillMaxWidth().height(60.dp),
            shape = RoundedCornerShape(16.dp),
        ) {
            Icon(painterResource(R.drawable.ic_clock), contentDescription = null, modifier = Modifier.size(24.dp))
            Text("  Start a feed timer", fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        }
        SectionLabel("Or log it by hand")
        kinds.filter { memories || it.choice != LogChoice.MEMORY }.chunked(PER_ROW).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { kind -> KindButton(kind, onPick) }
                repeat(PER_ROW - row.size) { Column(modifier = Modifier.weight(1f)) {} }
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.KindButton(
    kind: Kind,
    onPick: (LogChoice) -> Unit,
) {
    OutlinedButton(
        onClick = { onPick(kind.choice) },
        modifier = Modifier.weight(1f).height(92.dp),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Line),
        colors =
            androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                containerColor = Color.White,
                contentColor = Ink,
            ),
        contentPadding =
            androidx.compose.foundation.layout
                .PaddingValues(4.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            IconTile(kind.icon, kind.tint)
            Text(
                kind.label,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 15.sp,
                maxLines = 1,
                autoSize = fitOnOneLine(13.sp),
            )
        }
    }
}
