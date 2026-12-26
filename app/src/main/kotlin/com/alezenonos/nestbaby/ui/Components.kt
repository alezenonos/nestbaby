package com.alezenonos.nestbaby.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.R
import com.alezenonos.nestbaby.logbook.Category
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.timeText
import com.alezenonos.nestbaby.ui.theme.CardFill
import com.alezenonos.nestbaby.ui.theme.FeedTint
import com.alezenonos.nestbaby.ui.theme.HealthTint
import com.alezenonos.nestbaby.ui.theme.Line
import com.alezenonos.nestbaby.ui.theme.MemoryTint
import com.alezenonos.nestbaby.ui.theme.Muted
import com.alezenonos.nestbaby.ui.theme.NappyTint
import com.alezenonos.nestbaby.ui.theme.Tint

/** The colour pair of an entry's category. */
internal val Category.tint: Tint
    @Composable
    @ReadOnlyComposable
    get() =
        when (this) {
            Category.FEED -> FeedTint
            Category.NAPPY -> NappyTint
            Category.HEALTH -> HealthTint
        }

/** The icon of one entry. */
@get:DrawableRes
internal val Entry.icon: Int
    get() =
        when (this) {
            is Entry.Bottle -> R.drawable.ic_bottle
            is Entry.Breastfeed -> R.drawable.ic_breastfeed
            is Entry.Solids -> R.drawable.ic_solids
            is Entry.Nappy -> R.drawable.ic_nappy
            is Entry.Medicine -> R.drawable.ic_medicine
            is Entry.Temperature -> R.drawable.ic_thermometer
            is Entry.Vaccine -> R.drawable.ic_vaccine
            is Entry.Growth -> R.drawable.ic_growth
            is Entry.Cream -> R.drawable.ic_cream
        }

/** A rounded card, with the look's own background unless it has another [color], with the designs' thin border. */
@Composable
internal fun Card(
    modifier: Modifier = Modifier,
    color: Color = CardFill,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = color,
        border = BorderStroke(1.dp, Line),
        content = content,
    )
}

/** A tinted rounded square holding an icon. */
@Composable
internal fun IconTile(
    @DrawableRes icon: Int,
    tint: Tint,
    size: Dp = 40.dp,
) {
    Box(
        modifier = Modifier.size(size).background(tint.background, RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = tint.foreground, modifier = Modifier.size(22.dp))
    }
}

/** A small pill naming who logged an entry: "You" in teal, the other parent in purple. */
@Composable
internal fun ByBadge(by: String) {
    val tint = if (by == "You") FeedTint else MemoryTint
    Text(
        text = by,
        color = tint.foreground,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        modifier =
            Modifier
                .background(
                    tint.background,
                    CircleShape,
                ).padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

/**
 * One entry as a list row: icon, title and detail, time and who logged it, with its [day] where the list
 * does not say it, and a mark when it [hasPhoto]. [onClick] opens it.
 */
@Composable
internal fun EntryRow(
    entry: Entry,
    day: String? = null,
    hasPhoto: Boolean = false,
    onClick: () -> Unit = {},
) {
    Card(modifier = Modifier.fillMaxWidth().clickable(onClickLabel = "Open", onClick = onClick)) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconTile(entry.icon, entry.category.tint)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(entry.title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(entry.detail, fontSize = 13.sp, color = Muted)
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(timeText(entry.at), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                day?.let { Text(it, fontSize = 12.sp, color = Muted) }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (hasPhoto) {
                        Icon(
                            painterResource(R.drawable.ic_camera),
                            contentDescription = "Has a photo",
                            tint = NappyTint.foreground,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    ByBadge(entry.by)
                }
            }
        }
    }
}

/** A small grey capitalised heading above a group. */
@Composable
internal fun SectionLabel(text: String) {
    Text(text.uppercase(), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Muted)
}
