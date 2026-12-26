# Last feed shown big, and a + on each card: plan

Design: [`2026-12-25-today-cards-design.md`](../specs/2026-12-25-today-cards-design.md). Each step starts
with a failing test; the check is what shows it done.

1. **The last feed** (`logbook/LastFeed.kt`): which feed, how much, what, and when. Check: `LastFeedTest`.
2. **A card's kinds** (`quicklog/`): which kinds a short sheet offers. Check: `CardKindsTest`.
3. **Today** (`ui/TodayScreen.kt`, `ui/TodayCards.kt`): the new cards. Check: screenshots, light, dark, for a
   guest and at the largest font.
4. **Short sheets** (`ui/LogSheet.kt`, `ui/QuickLog.kt`): Check: screenshots; `CardSheetTest` on an emulator.
5. README, report, full checks, review.
