# Report: dates are written year first

| | |
|---|---|
| Date created | 2026-12-26 |
| Last edited | 2026-12-26 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review; merges last, after #158, #176, #163 and #167) |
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
- 73 screenshots are drawn again, on top of the features this merges after.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| Dates are written year first | unit tests, 15 seen failing before the change | 1 February 2026 is "2026-02-01" | as expected after it | ISOLATED | PASS |
| The calendar's typing field is year first | a throwaway screenshot of it | "2025-12-03" | as expected; "03/12/2025" before | ISOLATED | PASS |
| A date typed on a phone is read year first | `DateDialogTest` (emulator on GitHub, US English, run 51940234515) | the field asks for YYYY-MM-DD; 20260201 gives 1 February 2026 | as expected; the first run failed because the test looked for a hint that tests cannot see | INTEGRATED | PASS |
| Style and code smells | `ktlintCheck`, `detektMain`, `detektTest` | no findings | none | STATIC | PASS |
| Only dates changed on the screens | old and new screenshots compared, eight looked at, large text included | differences only where a date stands | as expected | ISOLATED | PASS |
| No day-first date is left | search of the app's code and tests | none | none | STATIC | PASS |
| Lint, coverage (80%), unit and screenshot tests, debug build | the Gradle tasks of `ciQuick` | pass | as expected | ISOLATED | PASS |
| Mutation tests, schema tests | GitHub | pass | see the pull request | ISOLATED | NOT_ASSESSED |

## Outstanding / next steps

- On a phone in another language than English, a date is still typed that language's way.
- The year-first typing field rests on the phone's own data for that region. The emulator test covers Android 16 only.
- `SignOutTest` ("without a connection the phone still signs out") failed once in a full run and passed alone. It does
  not touch dates. It looks like a test that sometimes fails by itself; the cause was not looked for.

## Change log

- 2026-12-26: created; the emulator result added.
