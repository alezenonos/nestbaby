# Report: Shared feed timer

| | |
|---|---|
| Date created | 2026-12-19 |
| Last edited | 2026-12-20 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | Complete |
| Related | Branch `claude/project-thread-093ayi`; design `docs/superpowers/specs/2026-12-19-memories-and-shared-timer-design.md` |

## Task

The human partner approved the design for memories and the shared feed timer ("Yes" to "Is it OK to
build? If so, the shared feed timer comes first, then memories."). This is the first of the two pull
requests: a breastfeed being timed is saved as it runs, so both phones show it, it survives closing
the app, and either parent can switch its side, stop it or discard it.

## Context

Before this change the timer lived in the open screen's state (`RunningFeed`): the other parent never
saw a feed in progress, and closing the app lost it. The server's `entry` table already had an
`ended_at` column, and the sync design already said a running feed is an entry with no end.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| How a running side is stored | A new table; an entry with no end | An ordinary breastfeed entry, saved at the start | No migration; sync rules (field by field, delete wins) already cover it; as the sync design says | Design, approved by the human partner |
| How the app tells a running side | `ended_at` empty; no minutes in the details | No minutes in the details (`Entry.Breastfeed.minutes` is null) | Breastfeeds logged by hand also have no `ended_at`, so an empty end alone would make every old breastfeed look running | Agent (recorded in the design's change log) |
| `ended_at` on a stopped side | Leave empty; the stop moment; start plus minutes | The stop moment, kept to the second | It is what the column means, and it links the sides of one feed: the clock counts from the first side by following ends that match the next side's start | Agent |
| "Set the end time" | A time picker; the breastfeed form | The breastfeed form, with the minutes run so far filled in (at most 180) | Reuses a screen parents know; saving gives the side its minutes and end | Agent |
| "Still feeding?" threshold | Any | One hour, measured from the feed's first side | Decided in the design | Human partner |
| Reminders while a feed runs | Hold feed reminders back while any feed is open; count an open feed as the latest feed, from its start | Count it from its start | Now that the timer is shared and survives closing the app, holding back would let a forgotten timer silence feed reminders on both phones (review finding); counting from the start still gives no reminder during a real feed when the interval is longer than the feed | Human partner (decision card, 2026-12-20) |
| Double taps before a save shows | Act on the book only; remember what this timer did | The timer remembers the side it just opened and the sides it stopped | The phone's database shows a change a moment later, so a second tap could start a second feed or stop a side twice (review finding) | Agent |
| Which earlier side is part of the feed | Any side that ended as this one began; the same parent on the other breast | The other breast, ending as this one began, stopped by the parent who started the next side | Two parents' feeds back to back must not join, yet a switch by the other parent must (review findings) | Agent |
| Two feeds open at once | Merge; show both | Show both, each with its own card | Design | Human partner (design) |

## What was done

- `logbook/FeedTimer.kt` (new): start (reopens a feed already open), switch, stop, discard;
  `openFeeds()`, `feedBegan()`, `askStillFeeding()`, `minutesBetween()`.
- `logbook/Entry.kt`: `Breastfeed.minutes` may be null (in progress, shown as "in progress");
  `Breastfeed.ended` added.
- `logbook/EntryDetails.kt`, `EntryRow.kt`, `DatabaseEntryStore.kt`,
  `sync/backend/PowerSyncEntryTable.kt`: minutes left out of the details while running; `ended_at`
  read, written and sent only when it changes.
- `logbook/RunningFeed.kt` and its test removed; `reminders/` reads running feeds from the logbook.
- Screens: Today shows a card for every open breastfeed with who started it, the side and the clock,
  and after an hour "Still feeding?" with "Stop now" and "Set the end time"; the timer screen works
  on the saved entry; the draft's "closing the app stops it" note is gone.
- Tests: `FeedTimerTest` (26), new cases in `EntryRowsTest`, `DatabaseEntryStoreTest`,
  `RemindersTest`, `ReminderSchedulerTest`; a new screenshot (`TodayStillFeedingScreenshot`) and
  updated references for Today and the timer screen; a two-phone test
  `C4_aFeedStartedOnOnePhoneIsStoppedOnTheOther`.
- README, the blueprint (status and open question) and the design (change log) updated.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| Start, switch, stop, discard save what the design's table says | `./gradlew :app:testDebugUnitTest` (`FeedTimerTest`) | Design table; 754 s rounds up to 13 min; 0 s is 1 min | All unit tests pass, 0 failures | ISOLATED | PASS |
| A running side round-trips through the phone's row; `ended_at` in UTC | `EntryRowsTest` | 14:12:34 in Nicosia is 12:12:34Z | Passed | ISOLATED | PASS |
| Stopping sends only end and details | `DatabaseEntryStoreTest` | Design: field-by-field changes | Passed | ISOLATED | PASS |
| An open feed on either phone holds back feed reminders | `RemindersTest`, `ReminderSchedulerTest` | Design: "on every phone that has it" | Passed | ISOLATED | PASS |
| Today cards and "Still feeding?" look as designed | Screenshot references recorded and inspected by eye | Design: card per open feed; prompt after 1 h | As designed | ISOLATED | PASS |
| Pull request review findings fixed | Codex on PR 41: a discarded side came back as "just started" and blocked new feeds; a second tap on switch opened two sides; the other parent's switch reset the clock | Each reproduced by a failing test first (3 failed), then fixed | `FeedTimerTest` 26 tests pass | ISOLATED | PASS |
| Full local CI (`./gradlew ci`: lint, detekt, ktlint, coverage, mutation, screenshots) | `./gradlew ci` after the review fixes | All green; mutation at least 90% | BUILD SUCCESSFUL; test strength 91%; no surviving mutant in `FeedTimer.kt` | ISOLATED | PASS |
| Review findings fixed | `code-review` over the diff: 6 important findings (endless loop when a side starts and switches in one second; double taps; a stop before the start on a phone whose clock is behind; an edited timed side keeping its old end, which the server would refuse; two parents' feeds joined; a forgotten timer muting reminders) | Each has a test that reproduces it | Regression tests added in `FeedTimerTest`, `RemindersTest`, `ReminderSchedulerTest`; all pass | ISOLATED | PASS |
| A feed started on one phone is stopped on the other | `C4_aFeedStartedOnOnePhoneIsStoppedOnTheOther` in the hand-started CI run 50596865990 on `021aaf6` (job "Two-phone sync (real backend)") | Design build plan; 4 min 30 s rounds up to 5 min | Job succeeded | DEPLOYED | PASS |
| Tests were seen failing before the code was written | | | The container's build could not download libraries (rate limits) while the tests were written, so the red step was not observed; mutation testing stands in for it | | NOT_ASSESSED |
| GitHub CI on the branch (lint, tests, build, schema, emulator, two-phone) | Runs 50596816424 and 50596865990 on `021aaf6` | All jobs green | All succeeded | INTEGRATED | PASS |
| Behaviour on a real phone across a restart | | | Not run by hand on a phone | | NOT_ASSESSED |

## Outstanding / next steps

- Memories: the second pull request of the design.
- An older build on the other phone would hide a running side (it cannot read a breastfeed without
  minutes); both phones need this build.
- If both phones stop the same feed while apart, the later stop wins, as for any edit (design).

## References

- Design: `docs/superpowers/specs/2026-12-19-memories-and-shared-timer-design.md`
- Sync design: `docs/superpowers/specs/2026-12-18-sync-design.md` (live feed timer)

## Change log

- 2026-12-19: created.
- 2026-12-20: pull request review findings fixed.
- 2026-12-20: the reminders rule for a running feed decided by the human partner; reminders design updated.
