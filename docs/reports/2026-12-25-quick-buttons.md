# Report: quick buttons on the log sheet

| | |
|---|---|
| Date created | 2026-12-25 |
| Last edited | 2026-12-25 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | Complete, waiting for the owner's review |
| Related | Branch `claude/project-thread-8bgaxq` |

## Task

"We could make it easier to log common things? E.g. for food we log solids as well as formula. A few
months ago solid was not necessary." The owner then chose quick buttons, asked for a way to limit the app to
what a family tracks, and asked for it to be built before the first store release goes out.

## Context

The + sheet showed the same nine buttons to every family. A 200 ml bottle took 12 taps: the form
started at 70 ml, offered 60, 90 and 120, and stepped by 10. A tapped food replaced the one before.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| How common things get quicker | Sorted buttons; quick buttons; arranged by hand | Quick buttons | Fewest taps | Owner |
| Hiding what is not tracked | Yes; no | Yes | Families track different things at different ages | Owner |
| Whose sheet hiding changes | The phone; the family | The phone, cleared at sign-out | Works offline, no server change, and each person logs different things | Agent; told to the owner, no objection |
| What counts as common | Last two weeks up to now; the 14 days before this week | The 14 days before this week | Buttons move on a Monday at most, never between two taps | Agent |
| What one tap may save | Every kind; feeds and nappies | Bottles and nappies, and starting the timer | A medicine dose must be typed (critical instance C3) | Agent |
| How several foods are stored | A list; one text with commas | One text with commas | Imported meals already are, so stored data and older versions keep working | Agent |
| The message after a one-tap save | Stay over forms; leave when one opens | Leave | It covered the Save button (found in review) | Agent |

## What was done

- `quicklog/`: the kinds, the top three, usual amounts, next bottle and side, card texts, and `SheetKinds`,
  which keeps what this phone hides.
- `feeding/Foods.kt`: several foods in one meal.
- `ui/LogSheet.kt`, `QuickCards.kt`, `QuickLog.kt`, `SavedBar.kt`: the sheet, its cards, saving in one tap,
  Undo. Refused-change messages now sit above the tab bar rather than over it.
- `ui/BottleForm.kt` (moved out of `Forms.kt`, which had reached detekt's size limit) and `FeedForms.kt`.
- `PhoneSettings` groups the reminders and the hidden kinds, which one phone keeps for itself.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| The rules follow the design | `QuickButtonsTest`, `SheetKindsTest`, `RememberedTest` | Values worked out by hand from the design | All pass | ISOLATED | PASS |
| The screens look as designed | Screenshot tests, looked at one by one | The design's cards, forms and list | Match | ISOLATED | PASS |
| One tap saves, Undo removes, a side starts the timer, a kind hides | `QuickButtonsScreenTest`, `QuickLoggingTest` on an emulator | Design | Compiled here; no emulator in this environment, so run by CI on the branch | INTEGRATED | See the pull request |
| Undo of an entry that has uploaded reaches the other phone | None in this change | The entry goes from both phones | Relies on the existing delete | - | NOT_ASSESSED |
| Hidden kinds are cleared at sign-out | `SheetKindsTest` covers clearing; the call at sign-out was read, not run | Everything shows again | - | STATIC | PARTIAL |

## Outstanding / next steps

- Merge after the first store version is on the owner's phone.
- The rules in the design marked as proposed are the agent's and not confirmed one by one.
- A family's first week has no earlier days to count, so it sees breastfeed, bottle and nappy with 60, 90
  and 120 ml until the next Monday.
- The bottle form still offers the last brand that was named, even when the last bottle named none; the
  quick button repeats the last bottle exactly.

## References

[Design](../superpowers/specs/2026-12-25-quick-buttons-design.md),
[plan](../superpowers/plans/2026-12-25-quick-buttons.md).

## Change log

- 2026-12-25: created.
