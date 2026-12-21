# Report: Percentile curves behind the growth line

| | |
|---|---|
| Date created | 2026-12-21 |
| Last edited | 2026-12-21 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review and CI) |
| Related | Step 2 of `docs/superpowers/specs/2026-12-21-growth-design.md`; builds on PR #85 |

## Task

Alexandros: "One feature missing ... is growth curves" and "Let's implement the ones you can". Goal of this change: draw the published percentile curves behind the baby's line, with the source shown and no advice.

## Context

PR #85 added the measurements and the line. The curves differ for girls and boys, and the app did not know which to draw.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Which tables | the publisher's own; a statistics package's copy | the publisher's own | The package's licence would bind the app; its numbers were used only to check ours | Agent |
| Use them now | wait for written permission; use under the data terms | use, with the source named | The terms allow free use for public health purposes; a paid release needs permission first (design, step 2) | Agent, for the owner to check |
| How to ask girl or boy | on the baby's profile; on the Growth screen | Off / Girl / Boy under the chart, starting on Off | Nobody is asked who does not want curves | Agent, for the owner to check |
| Where the answer lives | this phone; the baby | the baby | Both parents see the same | Agent |
| Say which percentile a baby is on | yes; no | no | Design: no judgement, no advice | Agent |

## What was done

- `res/raw/growth_standard.csv`: the extract, with its source and date in its first lines.
- `logbook/GrowthCurves.kt`: reads the table, cuts curves to the chart, saves the pick (`CurveChoice`).
- `ui/GrowthChart.kt`, `ui/GrowthScreens.kt`: the curves, the pick, how to read them and the source.
- `supabase/migrations/20261221220000_child_sex.sql`: an optional `sex` on the baby. Applied to the live server by the owner on 2026-12-21. `SyncedTables`, `Backend` and `FamilyView` carry it.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| The extract matches a second source | the 7,830 values up to day 1826 recomputed from the L, M and S numbers in the publisher's statistics package (version 1.1.0) | equal at the published three decimals | largest difference 0.0005 | STATIC | PASS |
| Values after day 1826 match a second source | the package stops there | | | STATIC | NOT_ASSESSED |
| The app reads the table right | `GrowthCurvesTest` | published values at birth and twelve months; curves never cross | 0 failures | ISOLATED | PASS |
| New tests failed first | `:app:testDebugUnitTest` before the code existed | does not compile | did not compile | ISOLATED | PASS |
| A parent can pick, a guest cannot, nothing but girl or boy is taken | `supabase/tests/run.sh` | as stated | as stated | ISOLATED | PASS |
| A refused pick is reported to the parent | `RefusalsTest`, seen failing first | the usual "couldn't be saved" message | as expected | ISOLATED | PASS |
| Screens look right | two new screenshots, looked at | five curves, numbers readable, source shown | as expected | ISOLATED | PASS |
| Whole suite | `scripts/local-ci.sh` | all green | see the pull request comment | ISOLATED | see PR |
| The live server has the optional `sex`, girl or boy only | read-only query of its columns and checks, 2026-12-21 | as in the migration | as in the migration, recorded in its migration list | DEPLOYED | PASS |
| The pick reaches the other phone | not covered by the two-phone tests | arrives | not run | DEPLOYED | NOT_ASSESSED |

## Outstanding / next steps

- Before a paid or promoted release: written permission from the publisher.
- Step 3: growth rows from an imported file.

## Change log

- 2026-12-21: created.
- 2026-12-21: the migration is live; merged with main.
