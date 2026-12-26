# Report: Log the right hour when the clocks go back

| | |
|---|---|
| Date created | 2026-12-26 |
| Last edited | 2026-12-26 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress |
| Related | Issue #189 (NB05) |

## Task

Alexandros asked to check an outside audit of the app against the code, open issues for what is right, and fix them with
proof. This one: Fix the audit's fifth finding: what is logged in the second of the two hours, on the night the clocks go back, is saved an hour early.

## Context

In Cyprus 03:00 to 04:00 comes twice on the last Sunday of October. The app saved every time in it as the first of the two, so a later entry could show before an earlier one and a reminder could ring an hour early.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Which of the two hours a time means | Ask; the first; the latest that has already been | The latest that has already been | Parents log what just happened, and at night nobody should be asked | Agent |
| Order of the log | By clock time; by the moment it happened | By the moment | Clock time repeats that night | Agent |

## What was done

- `logbook/Moments.kt` turns a clock time into a moment by that rule, with the time on the phone when the parent tapped save.
- The log keeps each entry's moment and is sorted by it (`logbook/Logbook.kt`).
- Reminders count from the moment of the entry (`reminders/`); those saved by the version before are still read.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| C3: what is logged in the second hour is kept in it, and in order | `DatabaseEntryStoreTest`, `MomentsTest` with 2026-10-25 in Cyprus; they failed with the old code put back | 01:05 UTC for 03:05 the second time | 01:05 UTC | ISOLATED | PASS |
| C3: an edit that leaves the time alone does not move the entry | `DatabaseEntryStoreTest` | Same moment | Same moment | ISOLATED | PASS |
| C4: an edited side never ends before it begins, which the server would refuse | `DatabaseEntryStoreTest`; both halves failed before the check was added | 01:40 UTC for a side from 01:20 UTC given 20 minutes | 01:40 UTC | ISOLATED | PASS |
| Reminders ring an interval after the entry | `RemindersTest` | The interval, in real time | The interval | ISOLATED | PASS |
| Style, lint, unit tests, coverage, mutation and screenshots | `scripts/local-ci.sh` | No failure | See the table on the PR | STATIC, ISOLATED | See the PR |
| It works on a device | Emulator tests on GitHub, on all the audit's fixes together | Green | See the PR | INTEGRATED | See the PR |
| It works on a real phone | Not tried |  |  | DEPLOYED | NOT_ASSESSED |

## Outstanding / next steps

- A parent who logs, in the second hour, something from the first hour with a time that has come twice gets the second. The time cannot be told apart on the screen.
- Handing over in the night plan still takes the first of the two hours.

## Change log

- 2026-12-26: created.
- 2026-12-26: after the review of the pull request, a side's end is worked out from its start.
