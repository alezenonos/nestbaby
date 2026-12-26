package com.alezenonos.nestbaby.ui.exporting

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.exporting.CopySize
import com.alezenonos.nestbaby.exporting.notCopiedText
import com.alezenonos.nestbaby.exporting.onlyHereText
import com.alezenonos.nestbaby.ui.CopyNews
import com.alezenonos.nestbaby.ui.FamilyTab
import com.alezenonos.nestbaby.ui.Openers
import com.alezenonos.nestbaby.ui.ParentTools
import com.alezenonos.nestbaby.ui.Setting
import java.time.LocalDate

/** The reminder on the Memories tab that [count] photos are in no saved copy; [shared] with another parent. */
internal class CopyReminder(
    val count: Int,
    val shared: Boolean,
    val onSave: () -> Unit,
    val onLater: () -> Unit,
)

/** This tab's reminder [today]; null when every photo is in a copy, or it was hidden less than a week ago. */
internal fun FamilyTab.copyReminder(today: LocalDate): CopyReminder? =
    CopyReminder(open.copies.missing, view.hasOtherParent, open.onCopy, open.copies.onLater)
        .takeIf { open.copies.missing > 0 && open.copies.mayRemind(today) }

/** What the tabs say about photos that are in no copy, as [tools] know it now. */
@Composable
internal fun copyNews(tools: ParentTools?): CopyNews {
    val copies = tools?.copies ?: return CopyNews()
    val size by copies.size.collectAsState(CopySize())
    val copied by copies.record.state.collectAsState()
    return CopyNews(size.new, copied::due) { copies.record.later(LocalDate.now()) }
}

/** The Family tab's row that opens saving a copy, which says so while photos are in none. */
@Composable
internal fun CopyRow(open: Openers?) {
    val missing = open?.copies?.missing ?: 0
    val detail = if (missing > 0) notCopiedText(missing) else "The whole log as one file you keep"
    Setting("Save a copy", detail, onClick = open?.onCopy)
}

/** The [reminder] as a card. */
@Composable
internal fun CopyReminderCard(reminder: CopyReminder) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(onlyHereText(reminder.count, reminder.shared), fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text(
                "We don't keep photos on our server. A saved copy brings them back if a phone is lost.",
                fontSize = 15.sp,
                lineHeight = 21.sp,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = reminder.onSave) { Text("Save a copy", fontSize = 15.sp) }
                TextButton(onClick = reminder.onLater) { Text("Not now", fontSize = 15.sp) }
            }
        }
    }
}
