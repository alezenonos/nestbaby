# Report: Count feeds quickly in a long history

| | |
|---|---|
| Date created | 2026-12-26 |
| Last edited | 2026-12-26 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress |
| Related | Issue #193 (NB08) |

## Task

Alexandros asked to check an outside audit of the app against the code, open issues for what is right, and fix them with
proof. This one: Measure, and if needed fix, the audit's eighth finding: totals may be slow over a long history.

## Context

To know whether a bottle or a side is a feed of its own, the app looked through the whole log, once for every entry. The first-year page asks about every feed of the year.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Fix it or leave it | Leave it, as no screen was seen to be slow; look entries up by time | Look them up by time | Measured: the time grows with the square of the log, and the change is a few lines | Agent |
| Where the lookup lives | In the database; in the log on the phone | In the log, worked out when first asked for | No change to what is saved | Agent |

## What was done

- `logbook/Neighbours.kt` keeps, once asked, the sides by when they ended and the imported bottles by moment, and looks there.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| Counting the feeds of 10,000 entries takes no longer than its size asks | Timed on the build machine, before and after | In step with the number of entries | From about 210 to 240 ms down to 2 ms | ISOLATED | PASS |
| 60,000 entries are counted within 5 seconds | `LongHistoryTest`; without the change it was stopped at 5 seconds | Within 5 seconds | Well under 1 second | ISOLATED | PASS |
| C3: the totals are the same as before | `LongHistoryTest` holds 20 made-up logs of 400 entries against the rules written out one by one | The same | The same | ISOLATED | PASS |
| Style, lint, unit tests, coverage, mutation and screenshots | `scripts/local-ci.sh` | No failure | See the table on the PR | STATIC, ISOLATED | See the PR |
| It works on a device | Emulator tests on GitHub, on all the audit's fixes together | Green | See the PR | INTEGRATED | See the PR |
| It works on a real phone | Not tried |  |  | DEPLOYED | NOT_ASSESSED |

## Outstanding / next steps

- Not timed on a phone, which is several times slower than the build machine.

## Change log

- 2026-12-26: created.
