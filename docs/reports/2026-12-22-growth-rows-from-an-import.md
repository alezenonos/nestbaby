# Report: Growth rows from an imported file

| | |
|---|---|
| Date created | 2026-12-22 |
| Last edited | 2026-12-22 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review and CI) |
| Related | Step 3 of `docs/superpowers/specs/2026-12-21-growth-design.md`; builds on PRs #85 and #87 |

## Task

Alexandros: "Let's implement the ones you can", about growth curves. Goal of this change: the measurements already in the family's export file show on the growth line, without typing them again.

## Context

The import (PR #87) counted growth rows as "not brought in yet". The app can now keep growth entries (PR #85).

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| A measurement outside what the form accepts | drop the row; drop that measurement; keep it | drop that measurement, with the reason in the summary | The same rule as temperatures; the rest of the row is still true | Agent |
| Pounds and inches | convert; leave out with the reason | leave out | The import already treats other units so, and no file with them has been seen | Agent |
| The baby's sex in the file | use it to pick the curves; ignore it | ignore it | The curves start on Off until a parent picks (design, step 2) | Agent |

## What was done

- `importing/`: a growth row becomes one growth entry, to the gram and the millimetre. It is a new line in the summary's counts. Choosing a file that was brought in before adds just its growth rows.
- README and import design: growth is no longer in the list of what stays out.
- No database change.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| New tests failed first | `:app:testDebugUnitTest --tests '*importing*'` before the code | does not compile | did not compile | ISOLATED | PASS |
| Growth rows are read, rounded, limited and counted | `NaraExportTest`, `ImportedRowsTest`, `ImportFlowTest` | the design's row mapping | 0 failures | ISOLATED | PASS |
| A real export's growth rows all come in | counted on the family's own file with a throwaway test, not committed; compared with a separate count of the file | every growth row, with as many weights, lengths and head sizes | the same (the numbers are the family's, so not given here) | ISOLATED | PASS |
| The summary looks right | two screenshots, looked at | growth among what comes in | as expected | ISOLATED | PASS |
| Whole suite | `scripts/local-ci.sh` | all green | see the pull request comment | ISOLATED | see PR |
| Imported growth reaches the other phone | not covered by the two-phone tests | arrives | not run | DEPLOYED | NOT_ASSESSED |

## Outstanding / next steps

- None in this change.

## Change log

- 2026-12-22: created.
