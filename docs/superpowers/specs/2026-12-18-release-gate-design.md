# Release gate design

Status: approved by the owner on 2026-12-18.

## Intent

Nothing broken reaches the family's phones. Before a version goes to the app store, one automated
run checks the exact commit being released, works out the status of every critical instance in
[`docs/assurance/assessment-plan.md`](../../assurance/assessment-plan.md) (C1 to C7), and builds
and uploads the app only if the framework's gate rule allows it.

## Goals

- One release run, started by pushing a version tag (`v0.1.0`), that runs every suite the
  project has on that commit.
- Each critical instance (C1 to C7) gets a status computed from test results, not written by hand.
- The R2 gate rule is applied by code: FAIL, BLOCKED or EXPIRED blocks; PARTIAL or NOT_ASSESSED
  blocks unless the owner signed off that gap for this version.
- The release artifact is built and uploaded only after the gate passes, together with an
  evidence report bound to the commit.

## Non-goals

- Changing everyday pull-request CI (the quick checks stay as they are).
- Writing the missing tests for C1 to C7. Each is its own later, small PR.
- Counting exploratory QA by an AI agent as evidence for C1 to C7. QA is required for every
  release, but as its own check (see "Exploratory QA").

## Anti-goals

- A release that passes because a suite was skipped, had no tests, or lacked its secrets.
- A status that averages a critical failure away.
- A gate the owner cannot read: the evidence report is plain language, one row per claim.

## Constraints

- The hosting plan does not enforce branch protection on the private repository, so the gate
  cannot stop a tag being pushed. "Blocked" means the release artifact is never built or uploaded.
- Actions minutes are limited: the battery runs only on version tags and by hand, never on
  ordinary pushes.
- The end-to-end sync suite needs the live backend and test accounts; it uses the test family
  only (L5-TST-08).
- The repository rule stands: no commit, push or PR without the owner's go-ahead.

## Approaches considered

1. **Tag-started release workflow with a gate script (chosen).** Every suite runs on the tagged
   commit; a small script turns the test results into C1 to C7 statuses and applies the rule.
   Deterministic, cheap (runs only per release), and produces the evidence report the framework
   asks for.
2. **Require green CI on main and release by hand.** Cheapest, but nothing computes C1 to C7,
   the costly suites may not have run on that commit, and nothing stops a release when they fail.
3. **Hosted branch protection with required checks.** Not available on the current plan for a
   private repository, and it gates merges, not releases.

## Design

### 1. The battery (release workflow, on `v*` tags and by hand)

| Suite | What it proves | Evidence class |
|---|---|---|
| `./gradlew ci` (lint, unit tests, coverage, mutation, screenshots, build) | Code quality and logic | ISOLATED |
| Emulator integration tests | Screens and journeys on a real Android image | INTEGRATED |
| Schema tests on a throwaway database | Access rules, family isolation on the server | INTEGRATED |
| Two-phone sync test against the live backend | Sync between two signed-in phones | DEPLOYED |
| Release build tests (once a release build exists) | The shipped artifact, not the debug one (L5-ART-06) | INTEGRATED |

In this workflow a missing secret or an empty suite **fails** the run. The everyday CI keeps its
softer behaviour.

### 2. Tests name the claim they prove

A test that is evidence for a critical instance starts its name with the claim's ID, the same
way in every suite, so the ID reaches the JUnit-style result files without extra tooling:

- unit tests: `` fun `C3 a dose is shown as it was entered`() ``; a parameterized test also
  starts its case name with the ID (`@ParameterizedTest(name = "C3 {0} ...")`), because the
  result file names each case by that, not by the function;
- emulator tests (names there cannot hold spaces, and ktlint wants a backticked name to start
  with a capital): ``fun `C3_doseIsShownAsEntered`()``;
- schema tests: the check's description starts with `C2 `; the release workflow turns each
  check's `ok:` or `FAILED:` line in the log into one result.

Several IDs may lead one name (`C1 C5 ...`, `C1_C5_...`). An ID that is not in the assessment
plan fails the run, so a typo cannot hide evidence. Every suite writes JUnit-style XML results;
the schema runner gains that output.

### 3. The gate script

Reads every result file of the run and, for each of C1 to C7:

- **PASS**: at least one labelled test ran and every labelled test passed;
- **FAIL**: any labelled test failed;
- **BLOCKED**: a labelled test was skipped, or a required suite produced no results or its job
  step failed (then every claim not already FAIL is BLOCKED, since its evidence may be missing:
  the database checks, for one, stop at the first failure);
- **NOT_ASSESSED**: no labelled test exists.

A claim the assessment plan marks PARTIAL stays PARTIAL even when all its tests pass: the tests
prove only the part the plan names. It also fails the run if any test failed, labelled or not. The script never sets EXPIRED.

The script is plain Python with only the standard library (builder's call: no new build
dependency, and it runs the same on a CI runner and on the owner's computer).

The claims and their wording are read from the assessment plan's critical-instance table, so
the plan stays the single list.

Then the R2 rule: FAIL, BLOCKED or EXPIRED blocks. PARTIAL or NOT_ASSESSED blocks unless
`docs/releases/<version>-signoff.md` exists at the tagged commit and lists that ID with the
owner's reason (`- C6: <reason>`). A sign-off covers one version only and cannot turn FAIL or
BLOCKED into a pass. The QA record (see "Exploratory QA") is checked in the same step.

The script's own rules are tested with hand-written result files whose expected statuses come
from this document, not from running the script.

### 4. Build, report and upload

Only when the gate passes:

1. Build the signed release bundle.
2. Write the evidence report: version, commit, run link, each claim with status, evidence class,
   the tests behind it and any sign-off.
3. Keep bundle and report on the run page (90 days), and on a version tag upload the bundle to
   the app store's internal testing track.

As built (the fourth change): the upload key, its passwords and the store account live in
repository secrets; a missing one fails the job by name. The release build is signed with the
upload key (the store re-signs it with the app's own key) and refused if it comes out unsigned.
versionName comes from the tag, versionCode from the workflow's run number, which only grows. A
run started by hand builds the signed bundle but never uploads it; that serves the first upload,
which the store accepts only by hand. Every release is named "not yet assessed under the
framework" until the adoption assessment is complete. A separate release record (GitHub release)
was left out: the run page already keeps the bundle and the report.

## Exploratory QA (required for every release)

The owner decided on 2026-12-18 that every release goes through QA. An AI agent drives the app
on an emulator through a device-control tool, walks the main journeys and lists what looks wrong.
It runs on the owner's computer (the cloud machine has no emulator support) on a release
candidate, and its findings are written to `docs/releases/<version>-qa.md`:

- a `Candidate:` line naming the commit that was tested;
- one line per finding, `- BLOCKING: ...` for one that must be fixed before release, or
  `- NOTE: ...` for one that need not be.

The gate blocks when the QA record is missing, names no candidate, or holds any `BLOCKING`
line. A finding that is fixed is changed to `NOTE` with the fix named. Its findings are not PASS
evidence for C1 to C7: the agent judges its own expected results and does not repeat exactly.
Every real finding becomes a scripted test, so the next release checks it in the gate.

Waiting, added on 2026-12-25 at the owner's request: when the missing record is the only thing
that blocks, the gate says "waiting for your check" (exit 3) and a run started by hand is not
marked as failed. The rule is unchanged: the release is not allowed, and the bundle is built only
when the gate's decision is "allowed". Any other reason, such as a failed suite, a claim without
a sign-off or an open `BLOCKING` line, still fails the run, and so does a tag without a record.

## Order of work (each a small PR)

1. Gate script, its tests and the evidence report (works on any result files).
2. Release workflow running the battery and the gate, stopping before signing.
3. Labels on existing tests for C1 to C7; the schema runner's result output.
4. Release build, signing and store upload, once the owner has the store account.

## Left to the builder

File and task names, the report's exact layout, and how the emulator annotation reaches the
result XML.

## Open for the owner

- Who may sign off a gap: only the owner (assumed).
