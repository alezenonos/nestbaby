# Report: show the age in years after the first birthday

| | |
|---|---|
| Date created | 2026-12-25 |
| Last edited | 2026-12-25 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review) |
| Related | Branch `claude/project-thread-qp9y1m` |

## Task

The Today screen gave a one-year-old's age as "53 weeks old". The human partner asked for "1 year and 1 week" instead.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Up to the first birthday | as it was; months | as it was | Not asked for | Agent |
| From the first birthday | years and weeks | years and weeks | Asked for | Human partner |
| After a whole month since the birthday | weeks, up to 52; months | months | "1 year and 40 weeks" is as hard to read as "92 weeks" | Agent, told to the human partner |
| In the week after a birthday | "1 year"; years and days | years and days | A newborn's first week is in days too | Agent |

## What was done

- `logbook/Format.kt`: `ageText` counts from the last birthday once there is one.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| The age reads as decided on each side of every change | `FormatTest`, ten dates from the calendar, failing before the change | the ten texts | as expected | ISOLATED | PASS |
| Ages under one year are unchanged | `FormatTest`, the earlier test | unchanged | as expected | ISOLATED | PASS |
| The longer text on a phone | by hand | fits below the name | not run | DEPLOYED | NOT_ASSESSED |

The results of every suite are in the local checks table on the pull request. The emulator and two-phone tests cannot
run in a cloud container.

## Outstanding / next steps

- None.

## Change log

- 2026-12-25: created.
