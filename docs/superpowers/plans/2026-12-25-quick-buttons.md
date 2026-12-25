# Quick buttons: plan

Design: [`2026-12-25-quick-buttons-design.md`](../specs/2026-12-25-quick-buttons-design.md). Each step
starts with a failing test; the check is what shows it done.

1. **Rules** (`quicklog/`): the top three kinds, the usual amounts, the next bottle and side, what a card
   says, and which kinds a phone hides. Check: `QuickButtonsTest`, `SheetKindsTest`.
2. **Several foods** (`feeding/Remembered.kt`): foods in a text, tapping, what is offered. Check:
   `RememberedTest`.
3. **Sheet**: cards, everything else, choosing what to log. Check: screenshots, `LogSheetTest`.
4. **One tap** (`NestBabyApp`): save, Undo, change; the timer's sides. Check: `QuickButtonsScreenTest` on an
   emulator.
5. **Forms**: the bottle starts at the last amount with the milk folded; solids take several foods. Check:
   screenshots, `QuickLoggingTest`.
6. **Sign-out** clears the hidden kinds, as it does the reminders.
7. README, report, full checks, review.
