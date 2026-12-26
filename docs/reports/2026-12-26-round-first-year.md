# Report: Round the first-year page's litres and hours to the nearest

| | |
|---|---|
| Date created | 2026-12-26 |
| Last edited | 2026-12-26 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress |
| Related | Issue #192 (NB07) |

## Task

Alexandros asked to check an outside audit of the app against the code, open issues for what is right, and fix them with
proof. This one: Settle the audit's seventh finding: the printed first-year page drops part litres and part hours.

## Context

The page showed 1.9 litres as 1 litre and 1 hour 59 minutes as 1 hour. That was on purpose, so that the page never says more than was logged. The audit calls it misleading.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| How to round | Down, as before; to the nearest | To the nearest | It is what people expect of a round number, and closer to what was logged | The project's coordinator; Alexandros can reverse it |
| Less than half of one | 0; "Under 1 litre" | "Under 1 litre" or "Under 1 hour" | 0 would deny feeds that were logged | Agent |

## What was done

- `printing/YearTotal.kt` rounds to the nearest whole litre and hour.
- The emulator test of the page (`PrintButtonsTest`) expected no litres for one bottle of 120 ml; it now expects "Under 1 litre".

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| 499, 500, 999, 1,000 and 1,001 ml, and 29, 30, 59, 60 and 61 minutes | `FirstYearTest`; 3 cases failed with the old rounding put back | Under 1, 1, 1, 1, 1 | Under 1, 1, 1, 1, 1 | ISOLATED | PASS |
| Style, lint, unit tests, coverage, mutation and screenshots | `scripts/local-ci.sh` | No failure | See the table on the PR | STATIC, ISOLATED | See the PR |
| It works on a device | Emulator tests on GitHub, on all the audit's fixes together | Green | See the PR | INTEGRATED | See the PR |
| It works on a real phone | Not tried |  |  | DEPLOYED | NOT_ASSESSED |

## Outstanding / next steps

- Not looked at on paper.

## Change log

- 2026-12-26: created.
