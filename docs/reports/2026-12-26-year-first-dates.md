# Report: dates are written year first

| | |
|---|---|
| Date created | 2026-12-26 |
| Last edited | 2026-12-26 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (screenshots, full run and review to come) |
| Related | branch `claude/project-thread-3weov2` |

## Task

"Date on top should use the format yyyy-mm-dd", then "This is to avoid confusion with us format and eu format where
possible". Goal as understood: no all-number date in the app can be read as either day first or month first.

## Context

The app wrote dates day first ("18-12-2026") through one function, `dateText`. The calendar's typing mode took dates
as dd/mm/yyyy on English phones.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Which dates change | the top one; every all-number date | every one | The reason he gave holds for all, and two formats side by side would confuse more | Agent, from his second message |
| The weekday on top | keep; drop | keep: "Saturday 2026-12-26" | He asked about the format only | Agent |
| Dates with the month in words (albums, printed pages, the calendar's title) | change; leave | leave | They cannot be mixed up | Agent |
| Typing a date in the calendar | leave dd/mm/yyyy; year first | year first on English phones | It is where a mix-up would save a wrong day | Agent |
| Calendar on phones in another language | force; leave | leave | It follows the phone's language, as before | Agent |

## What was done

- `logbook/Format.kt`: `dateText` writes yyyy-MM-dd. Every screen that shows an all-number date uses it.
- `ui/WhenRow.kt`: the calendar takes typed dates year first on English phones, through a region whose English does so.
- `ui/GrowthScreens.kt`, `ui/FamilyScreen.kt`: dates written out by hand follow.
- Tests and comments follow. `DateDialogTest` is new.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| Dates are written year first | unit tests, 15 seen failing before the change | 1 February 2026 is "2026-02-01" | as expected after it | ISOLATED | PASS |
| The calendar's typing field is year first | a throwaway screenshot of it | "2025-12-03" | as expected; "03/12/2025" before | ISOLATED | PASS |
| A date typed on a phone is read year first | `DateDialogTest` (emulator, GitHub only; not seen failing first, as there is no emulator here) | 20260201 gives 1 February 2026 | not run yet | INTEGRATED | NOT_ASSESSED |
| Style and code smells | `ktlintCheck`, `detektMain`, `detektTest` | no findings | none | STATIC | PASS |
| Screenshots and the other suites | `scripts/local-ci.sh` | pass | not run yet | ISOLATED | NOT_ASSESSED |

## Outstanding / next steps

- Redraw the screenshots once the features waiting to merge are in, and check the dates on their screens.
- `SignOutTest` ("without a connection the phone still signs out") failed once in a full run and passed alone. It does
  not touch dates. It looks like a test that sometimes fails by itself; the cause was not looked for.

## Change log

- 2026-12-26: created.
