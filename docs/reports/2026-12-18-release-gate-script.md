# Report: release gate script

| | |
|---|---|
| Date created | 2026-12-18 |
| Last edited | 2026-12-18 |
| Author | Claude (Claude Code, cloud session) |
| Human partner | Alexandros |
| Status | Complete (first of four PRs in the release gate design) |
| Related | Branch `claude/project-thread-ht173e`; design `docs/superpowers/specs/2026-12-18-release-gate-design.md`; plan `docs/superpowers/plans/2026-12-18-release-gate-script.md` |

## Task

Alexandros: "We should add battery test suite to make sure we dont break anything before a
release." Goal as understood: a release gate that runs every suite on the commit being released,
works out the status of each critical instance (C1 to C7) and blocks a release the assurance
plan's R2 rule would not allow. This PR is the decision part: the gate script.

## Context

Before this change nothing defined a release: no release workflow, no release build, and the
hosting plan does not enforce branch protection on the private repository. C1 to C7 were all
NOT_ASSESSED and no test said which claim it covered. The app will ship through the Play Store.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Where the gate sits | Tag-started release workflow; green main + manual release; hosted branch protection | Tag-started workflow; "blocked" means the artifact is never built or uploaded | Protection is not enforced on this plan and gates merges, not releases | Alexandros approved the design |
| QA per release | Optional; required | Required: a per-version QA record with no open blocking finding | "A release should go through QA" | Alexandros |
| Is QA evidence for C1 to C7 | Yes; no | No; real findings become scripted tests | An agent exploring the app judges its own expected results and does not repeat exactly | Agent, approved with the design |
| First upload target | Production; internal testing | Internal testing track | Smallest blast radius | Agent, approved with the design |
| Who signs off a gap | Anyone; owner only | Owner only, one version per file | Framework: the accountable owner accepts residual risk | Agent, approved with the design |
| How a test names its claim | JUnit tags; annotations; name prefix | Name prefix (`C3 ...`, `C3_...`, schema `C2 ...`) | A name reaches the result XML of every suite with no extra tooling; tags and annotations would need it | Agent |
| Script language | Kotlin JVM module; Python standard library | Python standard library | No new build dependency; runs the same on a runner and a Mac | Agent |
| Missing suite (no results, or every test skipped) | Ignore; block every claim | Every claim not already FAIL is BLOCKED | Its evidence may be missing; missing evidence is not a pass | Agent, from the framework |
| Skipped labelled test | Ignore; BLOCKED | BLOCKED | A skipped test is not evidence | Agent, from the framework |
| Unknown label (`C9`) | Ignore; error | Input error, exit 2 | A typo must not hide evidence | Agent |

## What was done

- `tools/release_gate/gate.py`: reads the claims from the assessment plan's table, reads JUnit
  XML per suite (`--suite NAME:CLASS=FOLDER`), computes PASS / FAIL / BLOCKED / NOT_ASSESSED,
  applies the R2 rule with `docs/releases/<version>-signoff.md` and `<version>-qa.md`, writes a
  Markdown evidence report and exits 0 (allowed), 1 (blocked) or 2 (bad input).
- `tools/release_gate/test_gate.py`: 47 unit tests.
- `.github/workflows/ci.yml`: a `release-gate` job runs those tests (about a minute of runner time).
- `docs/releases/README.md`: the sign-off and QA record formats.
- README checks table and layout; assessment plan row L6-GATE-01 updated; design and plan docs.

## Verification / evidence

Commit: the PR's head commit.

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| Gate rules behave as the design says | `python3 -m unittest discover -s tools/release_gate -v` | 47 tests pass | 47 passed | ISOLATED | PASS |
| Tests catch changes to the rules | 20 hand-made mutants (dropped conditions, flipped checks) run against the tests | Every mutant killed | 20 of 20 killed | ISOLATED | PASS |
| Gate on the real plan with no results blocks | `gate.py --plan docs/assurance/assessment-plan.md --version v0.1.0 ... --suite unit:ISOLATED=<empty folder>` | Exit 1, C1 to C7 BLOCKED, QA missing | Exit 1, as expected | ISOLATED | PASS |
| CI job runs the tests | GitHub Actions on this PR | Green | Pending at time of writing | INTEGRATED | NOT_ASSESSED |
| `./gradlew ci` unaffected | No Kotlin or Gradle file changed | - | Not run | - | NOT_ASSESSED |
| Release workflow runs the battery | - | - | Not built (PR 2) | - | NOT_ASSESSED |
| Mutation testing of the script in CI | PIT covers Kotlin only | - | Not covered | - | NOT_ASSESSED |

## Outstanding / next steps

1. PR 2: release workflow on `v*` tags running `ci`, emulator, schema and two-phone sync suites
   (missing secrets fail), then this gate; stops before signing.
2. PR 3: rename existing tests that are evidence for C1 to C7 with their ID; schema runner writes
   JUnit XML.
3. PR 4: release build, signing and Play internal-testing upload, once Alexandros has the Play
   Console account and upload key.
4. QA tooling on Alexandros's Mac (a device-control MCP server) to produce the QA record.

## References

- Assurance Framework: https://github.com/alezenonos/assurance-framework-public
- `docs/assurance/assessment-plan.md`

## Change log

- 2026-12-18: created.
