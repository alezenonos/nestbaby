package com.alezenonos.nestbaby.ui.reports

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.alezenonos.nestbaby.reports.Reports
import com.alezenonos.nestbaby.ui.FullScreen

/** [content] with [reports] within reach of its screens, and the reports screen over it when opened. */
@Composable
internal fun ReportsHost(
    reports: Reports?,
    content: @Composable () -> Unit,
) {
    if (reports == null) return content()
    var open by rememberSaveable { mutableStateOf(false) }
    val access = remember(reports) { ReportsAccess(reports, { open = true }, { open = false }) }
    CompositionLocalProvider(LocalReports provides access) {
        Box(Modifier.fillMaxSize()) {
            content()
            val state by reports.state.collectAsState()
            if (open && state.parent) {
                BackHandler { open = false }
                FullScreen { ReportsScreen(state, access.onClose, reports::choose) }
            }
        }
    }
}
