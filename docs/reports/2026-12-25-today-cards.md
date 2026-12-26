# Report: Last feed shown big, and a + on each card

| | |
|---|---|
| Date created | 2026-12-25 |
| Last edited | 2026-12-26 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review and CI) |
| Related | Branch `claude/project-thread-y46q4z`, built on `claude/project-thread-2ql7f6` (the dark screen) |

## Task

Alexandros saw sketches of three ideas and chose "All three". This is the first two: the last feed shown big
on Today, and a + on each of its cards that opens a short sheet for just that card. The third, a page to
print, is a pull request of its own.

## Context

Today had four equal cards. When the last feed was stood in small grey words on one of them, and how much it
was did not show at all. The + sheet always offers everything.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| A + on each card | Without; with | With | The agent recommended leaving it out, as a bottle takes two taps either way; the owner saw that and wanted it | Owner |
| Layout | | As in the sketch | Approved | Owner |
| Which feed is "last" | Newest started; newest ended | Newest ended | One being timed has its own card on top, and "how much" is not known yet | Agent |
| Switched sides | Last side; whole feed | Whole feed, minutes added up, "both sides" | The app already counts it as one feed | Agent |
| Not recorded | "Not recorded"; leave it out | Leave it out | Less to read; the entry itself still says so | Agent |
| Growth in the health sheet | With; without | With | The health card counts it | Agent |
| When both large words do not fit | Shrink; stack | Stack | The point is reading it from a distance | Agent |

## What was done

- `logbook/LastFeed.kt`: which feed is the last, how much and what it was. It replaces `Logbook.lastFeed()`,
  which gave only a time, and `lastFeedText`.
- `quicklog/CardKinds.kt`: which kinds a card's short sheet offers.
- `ui/TodayCards.kt`: the new cards, moved out of `ui/TodayScreen.kt`.
- `ui/LogSheet.kt`, `ui/QuickLog.kt`, `ui/Destinations.kt`, `ui/NestBabyApp.kt`: the short sheets, over the
  same quick cards as the large one.
- README, design and plan. No database change.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| The last feed is the right one, with the right amount, kind and time | `LastFeedTest`, seen failing first | The design's rules, including midnight, missing amounts, switched sides and a running feed | As expected | ISOLATED | PASS |
| Each short sheet offers only its card's kinds, without those switched off | `CardKindsTest`, seen failing first | The design's rules | As expected | ISOLATED | PASS |
| The cards look like the sketch, light and dark, for a guest, on a narrow phone and at the largest letters | Screenshot references, looked at one by one | The approved sketch; nothing cut off or tiny | Two faults found and fixed (below) | ISOLATED | PASS |
| No other screen changed | The other screenshot references | No difference | Only screens that show Today changed | ISOLATED | PASS |
| A + opens its sheet, one tap saves, and the memory + opens the form | `CardSheetTest` on an emulator | The design | Passed in the hand-started CI run on this branch | INTEGRATED | PASS |
| Style, code smells, Lint, unit tests, coverage, mutation testing, debug build | `scripts/local-ci.sh` | Green | All green; test strength 90%. Mutation testing needed a second run: the first could not download a library | ISOLATED | PASS |
| It is quicker to read at night on a real phone | By hand | Readable at arm's length | Not tried | DEPLOYED | NOT_ASSESSED |

The review of the change found two faults, both fixed: the amount shrank to tiny letters when a long time
stood beside it on a narrow phone, and a third side begun within the same second was left out of its feed.
The second got a test that failed first.

## Outstanding / next steps

- Merge only after the full test build and after the dark screen.
- Next, from another approved plan: the "by this time yesterday" line under the two totals.
- The page to print, in its own pull request.

## References

- Design: `docs/superpowers/specs/2026-12-25-today-cards-design.md`.

## Change log

- 2026-12-25: created.
- 2026-12-26: merged the updated dark screen and the bug fixes on `main`. Feed reminders still count a feed being timed
  from its start; an imported bottle of both milks shows all its millilitres. New test in `LastFeedTest`; `RemindersTest`
  passes unchanged.
- 2026-12-26: merged with the nappy photos and the first-year page. Together they covered 79.9% of lines, under the bar
  of 80%, so logic that no test ran got tests: the + of each card (`TodayActionsTest`), which forms count as left
  unsaved (`LogChoiceTest`), and when the Growth screen tells of an early birth (`CurvesTest`).
