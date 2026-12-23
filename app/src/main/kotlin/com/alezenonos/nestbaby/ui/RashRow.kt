package com.alezenonos.nestbaby.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.ui.theme.Muted

/** "Nappy rash" and its switch: the whole row turns it on and off. */
@Composable
internal fun RashRow(
    rash: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .toggleable(rash, role = Role.Switch, onValueChange = onChange)
                .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Nappy rash", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        // The theme's outline is so pale that the switch looked disabled while off.
        val colors = SwitchDefaults.colors(uncheckedThumbColor = Muted, uncheckedBorderColor = Muted)
        Switch(checked = rash, onCheckedChange = null, colors = colors)
    }
}
