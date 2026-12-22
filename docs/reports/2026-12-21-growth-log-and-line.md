# Report: Log weight, length and head size, with a line over time

| | |
|---|---|
| Date created | 2026-12-21 |
| Last edited | 2026-12-21 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review and CI) |
| Related | Branch `claude/project-thread-awguc5`; design `docs/superpowers/specs/2026-12-21-growth-design.md` |

## Task

Alexandros noted that growth curves were missing, was shown three steps (log and line, percentile curves, rows from an imported file) and answered "Let's implement the ones you can". Goal of this change: step 1 only. A parent logs weight, length and head size and sees each as a line by age.

## Context

Growth was on the "Later" list of the product scope. Entries of every kind already share one table, form style, Timeline and sync, so growth is a new kind of entry rather than a new store.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Build in steps | one change; three | three, step 1 first | Each step is useful alone; the curves depend on reuse terms not yet settled | Alexandros (order), agent (one pull request each) |
| How a measurement is saved | one entry for any of the three; an entry each; a new table | one entry | Matches one clinic visit and one form | Agent |
| Limits on typed numbers | none; wide limits | 0.3 to 40 kg, 20 to 130 cm, head 15 to 60 cm | Catches grams typed as kilograms; they are not a judgement of what is usual | Agent, for the owner to check |
| Where it shows | a tab; a card on Today | a card, only once something was measured | Nothing new on screen for a family that does not measure | Agent, for the owner to check |
| Category | its own; health | health | Guests already see health entries; no new access rule | Agent, for the owner to check |
| Drawing the line | a chart library; the platform's canvas | canvas | One line and two axes do not justify a dependency | Agent |

## What was done

- `logbook/Growth.kt`, `GrowthDetails.kt`, `Entry.kt`, `EntryDetails.kt`: the new entry, its units and limits, the points and axis marks of the chart, and how it is saved.
- `ui/GrowthScreens.kt`, `ui/GrowthChart.kt`: the form, the Growth screen, the Today card and the chart. `NestBabyApp.kt`, `Destinations.kt`, `LogSheet.kt` and `TodayScreen.kt` lead to them.
- `supabase/migrations/20261221210000_growth_entries.sql`: the server accepts the new kind. **Not applied to the live server.**
- Tests: `GrowthTest`, additions to `EntryRowsTest`, `EntryTest`, `LargeFontTest` and the schema test, five new screenshot references and four changed ones (the + sheet has a new tile).
- README, product scope, database design and blueprint updated.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| Numbers are read, limited and written as designed | `:app:testDebugUnitTest` (`GrowthTest`, `EntryRowsTest`) | hand-worked values in the tests | 0 failures | ISOLATED | PASS |
| The unit tests failed before the code existed | not observed: they were written first but only run once the code compiled | a failure for each | not seen | ISOLATED | NOT_ASSESSED |
| The server refuses growth without the migration | `supabase/tests/run.sh`, migration left out | refused by `entry_type_check` | refused | ISOLATED | PASS |
| The server accepts it with the migration, other kinds unchanged | `supabase/tests/run.sh` | all checks pass | exit 0, 196 checks | ISOLATED | PASS |
| Screens look right | screenshots recorded and looked at | labels readable, nothing cut off | as expected | ISOLATED | PASS |
| Style, smells, lint, coverage, mutation, screenshots | `scripts/local-ci.sh` | all green | see the pull request comment | ISOLATED | see PR |
| Works on a device, with large text | emulator job, started by hand on the branch | green | see the pull request | INTEGRATED | see PR |
| Entries sync between phones | two-phone tests do not cover growth | arrives on the other phone | not run | DEPLOYED | NOT_ASSESSED |

## Outstanding / next steps

- **Apply the migration to the live server before a build with this change reaches a phone.** Until then the server refuses growth entries.
- Step 2: the published tables, their reuse terms, and asking whether to draw the girls' or boys' curves.
- Step 3: growth rows from an imported file, once the import saves entries.

## Change log

- 2026-12-21: created.
