# Report: Count a feed's real time over a clock change

| | |
|---|---|
| Date created | 2026-12-26 |
| Last edited | 2026-12-26 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress |
| Related | Issue #190 (NB04) |

## Task

Alexandros asked to check an outside audit of the app against the code, open issues for what is right, and fix them with
proof. This one: Fix the audit's fourth finding: a feed timed over a clock change is an hour out.

## Context

The length of a timed feed was the difference between two times on the clock. Ten minutes over the change came out as 70 in spring and as 1 in autumn, and in spring the app asked "Still feeding?".

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| What a length is | Difference on the clock; time that really passed | Time that really passed | It is what the parent means by ten minutes | Agent |
| Setting a length by hand over the change | Move the end by the clock; by real time | By real time | The end then matches the length | Agent |

## What was done

- `Logbook.passed` says how long ago an entry began in real time; the timer, its card, "Still feeding?", "ago" on Today and the "Cream applied" button use it.
- `Logbook.edited` sets the end of a feed that many real minutes after its start.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| C3: a feed from 00:55 to 01:05 UTC on 2026-03-29 and on 2026-10-25 in Cyprus is ten minutes, stopped or switched | `ClockChangeTest`; 6 of its 7 cases failed with the old code put back | 10 minutes, no question | 10 minutes, no question | ISOLATED | PASS |
| C3: a feed of an hour that ends at the clock time it began is an hour | Same | 60 minutes | 60 minutes | ISOLATED | PASS |
| C4: a feed made an hour longer over the clock change ends an hour later, though the clock shows the same time | `DatabaseEntryStoreTest`; failed before the end was found from the minutes | 01:30 UTC for 70 minutes from 00:20 UTC | 01:30 UTC | ISOLATED | PASS |
| Style, lint, unit tests, coverage, mutation and screenshots | `scripts/local-ci.sh` | No failure | See the table on the PR | STATIC, ISOLATED | See the PR |
| It works on a device | Emulator tests on GitHub, on all the audit's fixes together | Green | See the PR | INTEGRATED | See the PR |
| It works on a real phone | Not tried |  |  | DEPLOYED | NOT_ASSESSED |

## Outstanding / next steps

- Feeds already saved with a wrong length keep it.
- An end set by hand, much later, into the repeated hour is saved as the second of the two; its minutes are right.
- The night screen still uses clock time to decide whether half an hour passed since the last tap. In spring it may start again from its first step, once.

## Change log

- 2026-12-26: created.
- 2026-12-26: after the review of the pull request, a side's end is the moment that fits its start and minutes.
