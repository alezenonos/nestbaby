package com.alezenonos.nestbaby.ui.night

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.R
import com.alezenonos.nestbaby.night.NightPicture
import com.alezenonos.nestbaby.night.NightSays
import com.alezenonos.nestbaby.night.NightTap
import com.alezenonos.nestbaby.ui.theme.Muted

internal const val PICTURE_SHAPE = 320f / 220f

/** The lamp in the drawings: the one bright thing on the night screen, and last night's bar. */
internal val Lamp = Color(0xFFF3C78B)
private val OnLamp = Color(0xFF2A1B05)

/** One thing to do in the night, as [says] has it. [onClose] goes to the rest of the app. */
@Composable
internal fun NightScreen(
    says: NightSays,
    onTap: (NightTap) -> Unit,
    onClose: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(says.top, color = Muted, fontSize = 15.sp, modifier = Modifier.weight(1f))
            IconButton(onClick = onClose) {
                Icon(painterResource(R.drawable.ic_close), contentDescription = "Close", tint = Muted)
            }
        }
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Image(
                painterResource(says.picture.drawable),
                contentDescription = null,
                modifier = Modifier.fillMaxWidth().aspectRatio(PICTURE_SHAPE).clip(RoundedCornerShape(20.dp)),
            )
            Text(
                says.instruction,
                fontSize = 33.sp,
                lineHeight = 38.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier =
                    Modifier.semantics {
                        heading()
                        liveRegion = LiveRegionMode.Polite
                    },
            )
        }
        says.main?.let { main ->
            Button(
                onClick = { onTap(main.tap) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 84.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Lamp, contentColor = OnLamp),
            ) {
                Text(main.label, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
            }
        }
        says.quiet?.let { quiet ->
            TextButton(
                onClick = { onTap(quiet.tap) },
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp).heightIn(min = 56.dp),
                colors = ButtonDefaults.textButtonColors(contentColor = Muted),
            ) {
                Text(quiet.label, fontSize = 18.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            }
        }
        Text(
            says.note.orEmpty(),
            color = Muted,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        )
    }
}

@get:DrawableRes
internal val NightPicture.drawable: Int
    get() =
        when (this) {
            NightPicture.HAND -> R.drawable.night_hand
            NightPicture.CLOSE -> R.drawable.night_close
            NightPicture.FAR -> R.drawable.night_far
            NightPicture.SONG -> R.drawable.night_song
            NightPicture.BED_HAND -> R.drawable.night_bed_hand
            NightPicture.BED_CLOSE -> R.drawable.night_bed_close
            NightPicture.BED_FAR -> R.drawable.night_bed_far
            NightPicture.BED_SONG -> R.drawable.night_bed_song
            NightPicture.CUDDLE -> R.drawable.night_cuddle
            NightPicture.MILK -> R.drawable.night_milk
            NightPicture.SWAP -> R.drawable.night_swap
            NightPicture.SLEEP -> R.drawable.night_sleep
        }
