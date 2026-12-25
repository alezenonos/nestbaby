package com.alezenonos.nestbaby.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.InMemoryEntryStore
import com.alezenonos.nestbaby.logbook.Side
import com.alezenonos.nestbaby.logbook.YOU
import com.alezenonos.nestbaby.logbook.sampleLogbook
import com.alezenonos.nestbaby.sync.DailyLimit
import com.alezenonos.nestbaby.sync.SyncLabel
import com.alezenonos.nestbaby.sync.SyncNews
import com.alezenonos.nestbaby.sync.heldChanges
import com.alezenonos.nestbaby.ui.theme.NestBabyTheme
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDateTime

/** Daily entry limit design, 2026-12-25: Today says when changes wait on this phone, whatever else it shows. */
@RunWith(AndroidJUnit4::class)
class HeldChangesTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun theNoticeShowsAboveAFeedBeingTimed() {
        val now = LocalDateTime.of(2026, 12, 18, 16, 5)
        val book = sampleLogbook(now).add(Entry.Breastfeed(now.minusMinutes(3), YOU, Side.LEFT, null))
        val sync = MutableStateFlow<SyncNews?>(SyncNews(SyncLabel.SYNCED))
        val logging = Logging(InMemoryEntryStore(book), sync = sync)
        composeRule.setContent {
            NestBabyTheme { NestBabyApp(clock = { now }, ticking = false, logging = logging) }
        }
        composeRule.waitForIdle()

        sync.value = SyncNews(SyncLabel.WAITING, heldChanges(DailyLimit.LOGGED, waiting = 3))

        composeRule.onNodeWithText("3 changes are only on this phone").assertIsDisplayed()
    }
}
