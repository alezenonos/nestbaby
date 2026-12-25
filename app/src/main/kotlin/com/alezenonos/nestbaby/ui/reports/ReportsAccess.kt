package com.alezenonos.nestbaby.ui.reports

import androidx.compose.runtime.staticCompositionLocalOf
import com.alezenonos.nestbaby.reports.Part
import com.alezenonos.nestbaby.reports.Reports
import com.alezenonos.nestbaby.reports.used
import com.alezenonos.nestbaby.ui.FamilyTab
import com.alezenonos.nestbaby.ui.Invites
import com.alezenonos.nestbaby.ui.Openers

/** What the screens can do about reports: count what is used, and open or close the reports screen. */
internal class ReportsAccess(
    val reports: Reports,
    val onOpen: () -> Unit,
    val onClose: () -> Unit,
)

/** This phone's reports; null in a build that has none, where nothing about them shows. */
internal val LocalReports = staticCompositionLocalOf<ReportsAccess?> { null }

/** This tab, with opening an invite, the import or the copy screen counted for the usage summary. */
internal fun FamilyTab.counted(access: ReportsAccess?): FamilyTab {
    val reports = access?.reports ?: return this

    fun counting(
        part: Part,
        action: () -> Unit,
    ) = {
        reports.used(part)
        action()
    }
    return FamilyTab(
        view,
        Invites(counting(Part.INVITES, invites.onParent), counting(Part.INVITES, invites.onGuest), invites.live),
        onSignOut,
        reminders,
        Openers(
            onReminders = open.onReminders,
            onImport = counting(Part.IMPORT, open.onImport),
            onCopy = counting(Part.COPY, open.onCopy),
            onDeleteAccount = open.onDeleteAccount,
            onBaby = open.onBaby,
            festive = open.festive,
        ),
        membership,
    )
}
