# Report: label the tests that prove the critical instances

| | |
|---|---|
| Date created | 2026-12-19 |
| Last edited | 2026-12-19 |
| Author | Claude (Claude Code, cloud session) |
| Human partner | Alexandros |
| Status | Complete (third of four PRs in the release gate design) |
| Related | Branch `claude/project-thread-ht173e`; design `docs/superpowers/specs/2026-12-18-release-gate-design.md`; PRs 25 and 28 |

## Task

Alexandros: "Review pr comments and address. Start the next step as well." The next step: label
the existing tests that prove C1 to C7 so the release gate can find them, and give the schema
tests one result per check.

## Context

After PR 28 a version tag runs every suite and the gate, but no test named a critical instance,
so every claim came out NOT_ASSESSED, and the schema suite counted as a single result.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Which tests to label | Every related test; only tests whose assertion is part of the claim | Only tests whose assertion is part of the claim | A label is a claim of evidence; a loose one would overstate the gate's PASS | Agent |
| Partly covered claims | Label and let the gate say PASS; leave unlabelled; label and keep PARTIAL | Label, and the gate keeps a claim PARTIAL when the plan's table says PARTIAL | Every labelled claim is only partly covered (see the plan); PASS would be a false claim; PARTIAL needs the owner's sign-off, as the design's rule says | Agent, from the framework |
| Emulator test names | `C4_name()`; ``fun `C4_name`()``; lowercase `c4_` | ``fun `C4_name`()`` | ktlint 1.5.0 rejects a plain name starting with a capital (checked); a backticked name passes; names on Android cannot hold spaces | Agent |
| Schema results | One result for the run; one per check | One per check, from the `ok:` / `FAILED:` lines the test helpers already print | No change to the test runner; a failing check is named in the report | Agent |
| C5, C6 | Label something | Leave NOT_ASSESSED | No test exists: import does not save yet, and restore was never rehearsed | Agent |

Labels added (test name starts with the ID):

| Claim | Tests | Evidence class | Plan status now |
|-------|-------|----------------|-----------------|
| C1 | Schema: an entry must use a child of its own family; an entry cannot be moved to another family | INTEGRATED | PARTIAL: phone side not yet |
| C2 | Schema: non-members, removed members and signed-out users see and change nothing; an entry cannot be moved to another family | INTEGRATED | PARTIAL: live backend not checked |
| C3 | Unit: a dose kept as typed, a medicine summary with its dose, four time-picking rules; device: a logged medicine shows what was typed; two-phone: a medicine logged on one phone shows on the other with its dose | ISOLATED, INTEGRATED, DEPLOYED | PARTIAL: phones in different time zones not yet |
| C4 | Schema: three "a delete wins" checks; two-phone: offline entry arrives, delete wins over an offline edit, refused change undone and reported | INTEGRATED, DEPLOYED | PARTIAL: two edits to one entry's details keep the later one silently (accepted by the owner for now) |
| C7 | Two-phone: signing out clears the phone's copy | DEPLOYED | PARTIAL: removing a parent not yet |

## What was done

- Renamed 7 unit tests, 1 emulator test, 5 two-phone tests and 11 schema check descriptions.
- `gate.py`: `partial_in_plan` and `cap_by_plan`; PARTIAL needs a sign-off like NOT_ASSESSED.
- `results.py`: `--from-psql-log` turns each schema check into a result; the release workflow's
  schema job keeps its log (`tee`, with pipefail so a failure still fails the step).
- `HealthTest`: the parameterized test names each case `C3 <typed> is kept as <shown>`. Gradle
  writes a parameterized case under its display name (`[1] 2.5, 2.5` by default), which would
  have dropped the label.
- `gate.py`: a suite whose job step failed counts like a suite that ran nothing, because the
  database checks stop at the first failure and the later ones never report (found by the code
  review; the release was already blocked by the failed test, but the claims after it showed
  PASS or PARTIAL instead of BLOCKED).
- Assessment plan rows C1, C2, C3, C4, C7 and L6-GATE-01; design doc; `docs/releases/README.md`.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| Gate and summariser rules | `python3 -m unittest discover -s tools/release_gate -v` | All pass | 72 passed | ISOLATED | PASS |
| Schema log becomes one result per check | `supabase/tests/run.sh` on a local Postgres 16, then `results.py --from-psql-log` | Each check a result, labelled ones keep their ID | 64 results (16 labelled) plus the step, after merging main | ISOLATED | PASS |
| Renamed Kotlin tests pass ktlint | ktlint 1.5.0 CLI on `app/src/**/*.kt` | No finding in changed files | None in changed files (two pre-existing findings in `DraftScreenshotTest.kt`) | STATIC | PASS |
| Unit-test result names keep the label | `./gradlew :app:testDebugUnitTest --tests '*HealthTest' --tests '*EntryTest' --tests '*FormatTest'`, then the gate's `read_suite` and `statuses` on the XML | Each labelled test's `name` starts with its ID; C3 found | 46 tests, 0 failures; 10 names start with `C3 `; gate gives C3 PARTIAL from 10 tests | ISOLATED | PASS |
| Workflow file valid | `actionlint` 1.7.7 | No findings | No findings | STATIC | PASS |
| Emulator and two-phone tests still run under the new names | GitHub, on main or a hand-started run | Pass | Not run here (no KVM) | - | NOT_ASSESSED |

## Outstanding / next steps

1. The tests still missing for each claim (the "not yet" parts above), each its own small PR.
2. PR 4: release build, signing and Play internal-testing upload.
3. A first hand-started Release run, when the owner chooses to spend the minutes.

## References

- `docs/assurance/assessment-plan.md`; PRs 25 and 28.

## Change log

- 2026-12-19: created.
