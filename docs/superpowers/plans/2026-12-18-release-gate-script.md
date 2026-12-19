# Release gate script Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The first of the four PRs in the release gate design: a script that reads test results,
gives each critical instance a status, applies the R2 rule with sign-off and QA records, writes
the evidence report and exits non-zero when the release is blocked.

**Architecture:** One standard-library Python module, `tools/release_gate/gate.py`, with pure
functions (parse plan, collect results, decide statuses, apply rule, render report) and a thin
`main`. Unit tests in `tools/release_gate/test_gate.py` build their inputs in temporary folders.
A small CI job runs the tests.

**Tech Stack:** Python 3 standard library (`xml.etree`, `re`, `argparse`, `unittest`).

**Spec:** `docs/superpowers/specs/2026-12-18-release-gate-design.md`

## Global Constraints

- Statuses are exactly PASS, FAIL, BLOCKED, NOT_ASSESSED (script never sets PARTIAL or EXPIRED).
- Claims come from the `| C<n> | claim | control | status |` table in `docs/assurance/assessment-plan.md`.
- A label is one or more `C<n>` IDs leading a test name, separated by spaces or underscores.
- Sign-off file `docs/releases/<version>-signoff.md`, lines `- C<n>: <reason>`.
- QA record `docs/releases/<version>-qa.md`: needs a `Candidate:` line; any `- BLOCKING:` line blocks.
- Exit codes: 0 release allowed, 1 blocked, 2 bad input (unknown label, unreadable file, bad args).
- Expected statuses in tests come from the spec's rules, not from running the script.

## Review Focus

1. A required suite with no result files: every non-FAIL claim BLOCKED. Test `test_missing_suite_blocks_every_claim_not_failed`.
2. A labelled test that was skipped: BLOCKED, not PASS. Test `test_skipped_labelled_test_blocks`.
3. A sign-off naming a FAIL or BLOCKED claim: still blocks. Test `test_signoff_cannot_clear_fail_or_blocked`.
4. A label typo (`C9`, `c3`): run stops with exit 2 for unknown IDs; lowercase is not a label. Tests `test_unknown_label_is_an_input_error`, `test_lowercase_is_not_a_label`.
5. An unlabelled failing test: release blocked even though every claim passes. Test `test_any_failed_test_blocks_release`.

---

### Task 1: Statuses from results

**Files:** Create `tools/release_gate/gate.py`, `tools/release_gate/test_gate.py`

**Interfaces (produces):**
- `read_claims(plan_text: str) -> dict[str, str]` (ID to claim wording, in table order)
- `labels(test_name: str) -> list[str]`
- `read_suite(name: str, evidence_class: str, folder: Path) -> Suite` (`Suite.cases: list[Case]`, `Case(name, classname, outcome)` with outcome `passed|failed|skipped`)
- `statuses(claims, suites) -> dict[str, ClaimResult]` (`status`, `tests`, `evidence_classes`)
- `GateInputError` for exit 2

- [ ] Write failing tests: plan parsing (seven IDs from a fixture table), `labels("C3 dose")==["C3"]`, `labels("C1_C5_import")==["C1","C5"]`, `labels("c3 x")==[]`, `labels("dose C3")==[]`; PASS when all labelled pass; FAIL when one fails or errors; BLOCKED on skip; NOT_ASSESSED with no label; missing suite blocks; unknown label raises.
- [ ] Run `python3 -m unittest discover -s tools/release_gate -v`: fails (no module).
- [ ] Implement. `<error>` and `<failure>` both count as failed; `<skipped>` as skipped; result files found recursively (`*.xml`) under each suite folder.
- [ ] Run tests: pass.

### Task 2: Rule, sign-off, QA and report

**Interfaces (produces):**
- `read_signoff(text: str | None, claims) -> dict[str, str]`
- `read_qa(text: str | None) -> QaResult` (`ok: bool`, `reason: str`, `candidate: str | None`)
- `decide(results, signoff, qa, any_failed: bool) -> Decision` (`allowed: bool`, `reasons: list[str]`)
- `render_report(version, commit, claims, results, signoff, qa, decision) -> str` (Markdown)
- `main(argv) -> int`: `--plan`, `--version`, `--commit`, `--releases-dir`, `--report`, repeated `--suite NAME:CLASS=DIR`

- [ ] Write failing tests: NOT_ASSESSED + sign-off allowed; NOT_ASSESSED without sign-off blocked; sign-off cannot clear FAIL/BLOCKED; empty reason is not a sign-off; unknown ID in sign-off is an input error; QA missing / no candidate / BLOCKING line blocks; NOTE lines allowed; unlabelled failure blocks; `main` returns 0, 1 and 2 on matching inputs and writes the report naming version, commit, each claim's status and sign-off reason.
- [ ] Run: fails.
- [ ] Implement.
- [ ] Run: pass.

### Task 3: Wire-up and records

**Files:** Modify `.github/workflows/ci.yml` (job `release-gate`: checkout, run the unit tests), `README.md` (Checks table, layout), create `docs/releases/README.md` (sign-off and QA formats), `docs/reports/2026-12-18-release-gate-script.md`, update `docs/assurance/assessment-plan.md` L6-GATE-01 "Existing measures".

- [ ] Run the tests and a sample `main` run against the real assessment plan with no suites: expect exit 1, all claims NOT_ASSESSED/BLOCKED.
- [ ] Commit by path; ask nothing further (owner approved PR 1 on 2026-12-18), push, open PR.
