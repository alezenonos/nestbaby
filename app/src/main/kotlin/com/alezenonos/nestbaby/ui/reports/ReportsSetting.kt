package com.alezenonos.nestbaby.ui.reports

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.alezenonos.nestbaby.reports.ReportsState
import com.alezenonos.nestbaby.ui.FamilyTab
import com.alezenonos.nestbaby.ui.Setting

/** What this phone reports, which a parent can change; a guest's phone and a build without reports send none. */
@Composable
internal fun ReportsSetting(family: FamilyTab?) {
    val access = LocalReports.current?.takeUnless { family == null || family.view.isGuest }
    if (access == null) {
        Setting("Usage and crash reports", "Not collected")
    } else {
        val state by access.reports.state.collectAsState()
        Setting("Usage and crash reports", reportsSummary(state), onClick = access.onOpen)
    }
}

/** The Family tab's line for this [state]. */
private fun reportsSummary(state: ReportsState): String =
    when {
        state.crashes && state.usage -> "Both on"
        state.crashes -> "Crash reports on"
        state.usage -> "Usage summary on"
        else -> "Off"
    }
