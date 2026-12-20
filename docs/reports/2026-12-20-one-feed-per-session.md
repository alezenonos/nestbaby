# Report: a feed that switched sides counts once

| | |
|---|---|
| Date created | 2026-12-20 |
| Last edited | 2026-12-20 |
| Author | Claude (Claude Code, on the owner's Mac) |
| Human partner | Alexandros |
| Status | Complete, pending review |
| Related | Issue #46; branch `fix/one-feed-per-session` |

## Task

Third of the one-PR-each fixes from the emulator QA run of 2026-12-20: issue #46.

## Context

The feed timer stores each breast as its own entry: switching sides ends the running side and starts
the other, at the same minute, by the same parent (or recorded as changed by them). `feedBegan`
already joins those sides to find when a feed began. Today's Feeds card counted entries, so one
session with a switch showed 2 feeds.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Is a switched session one feed? | One feed; one per side | One feed | "Switching sides on the same session is one feed" | Owner, 2026-12-20 |
| Where a running feed counts from | Its start; only once it ends | Its start | "Count it from start" | Owner, 2026-12-20 |
| What joins two sides | The timer's existing rule (same minute, same parent, other breast); a time window | The existing rule, shared with `feedBegan` | One rule for "same feed" in the app; a window would be a new threshold the owner has not set | Agent |
| Storage | Merge the sides into one record (as the Nara Baby app does); keep per-side entries and count them joined | Count them joined | No data or sync change; the timer and the Entry screen keep working as they are. Cross-checked with Nara: it stores one record with each side's duration, so its count is one per session, the same result | Agent; Nara comparison shared with the owner in the issue |

## What was done

- `logbook/FeedTimer.kt`: the join step in `feedBegan` became `Logbook.sideBefore(next)`, the side of
  the same feed just before a given side.
- `logbook/Logbook.kt`: `summary` leaves out a breastfeed side that has a side before it, so a feed
  counts once and the last feed time is when its first side began.
- `LogbookTest`: three tests, written first.
- After review (Codex on PR 55): sides started, switched and stopped in the same second each look
  like the side before the other, so the first version counted that session as 0 feeds. The count now
  goes through `Logbook.startsAFeed`, which walks back from a side; in such a loop the side with the
  smallest id counts. A fourth test, written first, covers it.

## Verification / evidence

| Claim | Command or check | Expected (from the owner's rule) | Actual | Evidence class | Status |
|-------|------------------|----------------------------------|--------|----------------|--------|
| The bug reproduces | New tests on main's code | Switched feed counts 2 | 2 tests failed with expected 1, got 2 | ISOLATED | PASS |
| A switched feed counts once, last feed at its first side's start | `LogbookTest` | 1 feed, last feed 10:00 | As expected | ISOLATED | PASS |
| A running feed counts once, alone and after a switch | `LogbookTest` | 1 | 1 | ISOLATED | PASS |
| Sides that do not join stay separate: other parent back to back, same breast, a one-minute gap, sides typed by hand | `LogbookTest` | 2 each | 2 each | ISOLATED | PASS |
| Sides switched within one second count once, in either order, and with a running side after them | `LogbookTest` | 1 | 1 (failed before the change) | ISOLATED | PASS |
| Mutation testing | `:app:pitestDebug` | 90% or more | 91.5%; no surviving mutant in the new code | ISOLATED | PASS |
| Timer start time unchanged | Existing `FeedTimerTest` | Pass | Pass | ISOLATED | PASS |
| Style, Lint, all unit tests | ktlint, detekt, `testDebugUnitTest` | Pass | Pass | STATIC / ISOLATED | PASS |
| Full local suites, mutation testing | `scripts/local-ci.sh` | Green | See the PR comment | ISOLATED | See PR |
| On a device | Emulator | Card shows 1 after a switch | Not run | INTEGRATED | NOT_ASSESSED |
| CI on the branch | GitHub Actions | Green | Pending | INTEGRATED | NOT_ASSESSED |

## Outstanding / next steps

- Sides typed by hand on the Breastfeed form are never joined (they have no end time from the
  timer), so two typed sides still count as two feeds. That matches the rule above; say if they
  should join too.

## References

- Issue #46 and its comments (owner's rule, Nara cross-check).

## Change log

- 2026-12-20: created.
- 2026-12-20: same-second loop fixed after review.
