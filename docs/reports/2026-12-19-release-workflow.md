# Report: release workflow

| | |
|---|---|
| Date created | 2026-12-19 |
| Last edited | 2026-12-19 |
| Author | Claude (Claude Code, cloud session) |
| Human partner | Alexandros |
| Status | Complete (second of four PRs in the release gate design) |
| Related | Branch `claude/project-thread-ht173e`; design `docs/superpowers/specs/2026-12-18-release-gate-design.md`; PR 25 (gate script) |

## Task

Alexandros, asked whether to start the second release-gate PR: "Yes". Goal: a workflow that a
version tag starts, which runs every suite on that commit and then the gate script from PR 25.

## Context

PR 25 put `tools/release_gate/gate.py` on main, but nothing ran it. Everyday CI skips the costly
suites on pull requests and skips the two-phone sync test when its secrets are missing; a release
must not pass on a skip.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Trigger | Every push to main; version tags; by hand | Version tags (`v*`) and by hand with a version | Saves Actions minutes; a hand-started run checks a branch before tagging | Design, approved 2026-12-18 |
| Reuse ci.yml or a new workflow | Add release conditions to ci.yml; separate `release.yml` | Separate workflow | CI's skip-on-missing-secret and pull-request rules must not leak into the gate | Agent |
| What a job hands the gate | Raw result folders; a summary | A summary per job (`results.py`): test name, class, outcome, plus the job step's own outcome; results with no test that ran become a failed test | The sync test's raw results can hold the test accounts' passwords; Lint, detekt or mutation failures write no test results, so the step outcome carries them | Agent |
| Missing secret in the release | Skip with a warning; fail | Fail | A release needs the two-phone test to have run | Design |
| Schema suite granularity | Per test; one result for the run | One result for the run for now | The schema runner writes no per-test results; per-test output comes with the labelling PR | Agent |
| Gate job when a suite fails | Skip; run anyway | Run anyway (`if: always()`) | The report then says what blocked the release | Agent |
| Report detail | Generic "a test failed"; name each failed test and each suite that ran nothing | Name them | The owner reads the report on the run page, not logs | Agent |

## What was done

- `.github/workflows/release.yml`: jobs `checks` (`./gradlew ci`), `emulator`, `schema`, `sync`
  (missing secret fails), each uploading a summary artifact; job `gate` downloads them, runs
  `gate.py`, writes the report to the run page and as an artifact, and fails when blocked.
- `tools/release_gate/results.py` and its tests: the per-job summariser.
- `gate.py`: the report names each failed test and each suite that ran no test.
- README "Releasing" section; checks table and layout lines; assessment plan row L6-GATE-01.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| Summariser and gate rules | `python3 -m unittest discover -s tools/release_gate -v` | All pass | 60 passed | ISOLATED | PASS |
| Summary drops secrets | `test_keeps_only_names_classnames_and_outcomes` (a result file holding a password) | Password absent from the summary | Absent | ISOLATED | PASS |
| Workflow files are valid | `actionlint` 1.7.7 on `release.yml` and `ci.yml` | No findings | No findings | STATIC | PASS |
| Job-to-gate hand-off | Local run: summaries for checks and emulator, a failed schema step, no sync folder, then `gate.py` with the workflow's arguments | Exit 1; sync and schema named; claims BLOCKED | As expected | ISOLATED | PASS |
| Release workflow on GitHub | Not run: needs a tag or a hand-started run | - | - | - | NOT_ASSESSED |
| `./gradlew ci` / `scripts/local-ci.sh` | Not run here: no Kotlin or Gradle file changed, and this container has no Android SDK | - | - | - | NOT_ASSESSED |

## Outstanding / next steps

1. A first hand-started Release run on main (Actions > Release > Run workflow, version e.g.
   `v0.0.1`): it should end blocked, since no test is labelled and no QA record exists. Costs
   about an hour of Actions minutes across the four jobs; the owner decides when.
2. PR 3: label tests with C1 to C7; per-test schema results.
3. PR 4: release build, signing and Play internal-testing upload.

## References

- PR 25; `docs/releases/README.md`; `docs/assurance/assessment-plan.md`.

## Change log

- 2026-12-19: created.
