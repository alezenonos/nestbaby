# Report: adopt the assurance framework

| | |
|---|---|
| Date created | 2026-12-18 |
| Last edited | 2026-12-18 |
| Author | Claude (Claude Code, cloud session) |
| Human partner | Alexandros |
| Status | In progress (PR open, awaiting review) |
| Related | PR #19, branch `claude/project-thread-kcoomr` |

## Task

Alexandros asked: "we should adhere to the principles found here:
https://github.com/alezenonos/assurance-framework-public".

Restated: make the framework's principles the working rules of this repo, record the product's
risk tier, and list what the framework requires that the repo does not yet do.

## Context

The repo already had disciplined-delivery rules: test first, green CI as done, mutation testing,
a regression test for every bug, a report per task and a strict PR template. The framework adds a
shared vocabulary for evidence (statuses and evidence classes), a risk tier that decides which
controls are planned, critical instances that block a release, and rules against self-approval
and silent assumptions.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Risk tier | R1, R2, R3 | R2 now, R3 before a public release | First release is one family and most harm is recoverable; the irrecoverable harms are critical instances that block at any tier | Human (decision card) |
| Open the PR | Open now; read the plan first | Open now | Chosen on the same card | Human |
| Where the rules live | Copy the principles into the repo; link and summarise | Link the framework, summarise the day-to-day rules in CLAUDE.md | One source of truth; the framework is a draft and will change | Agent |
| Status of existing measures | Mark them PASS; mark NOT_ASSESSED | NOT_ASSESSED with an "existing measures" column | The framework forbids claiming a pass without evidence bound to a commit; no assessment has run | Agent |
| Gate rule at R2 | Default sign-off rule; strict rule | Default | The framework's default at R2; the owner can choose strict later | Agent |
| Gaps | Fix them in this PR; separate PRs | Separate PRs, critical first | One focused change per PR | Agent |

## What was done

- `CLAUDE.md`: new "Assurance" section (tier, statuses, evidence classes, independent expected
  values, critical failures block, no self-approval, no paid or destructive tests, ask on ambiguity,
  release label).
- `CONTRIBUTING.md`: links the framework and the assessment plan in the rules list.
- `docs/assurance/assessment-plan.md`: tier and reason, seven critical instances, R2 baseline
  controls with existing measures and gaps, NOT_APPLICABLE controls with reasons.
- `docs/reports/_TEMPLATE.md`: per-claim evidence table with evidence class and status.
- `.github/PULL_REQUEST_TEMPLATE.md`: rigor checklist adds negative cases, independent expected
  values, statuses in the report and updates to critical instances.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| The plan covers the framework's R2 REQUIRED list | Script: every ID marked REQUIRED in the R2 column of `methodology/baselines.md` (framework main, 2026-12-18) is searched for in the plan | All 70 IDs present as planned or NOT_APPLICABLE | First run found 4 missing (L6-AGR-11, L6-AIN-14, L6-TPA-15, L6-CHG-16), added; second run 0 missing | STATIC | PASS |
| The NOT_APPLICABLE reasons and gaps are right for this product | Owner review | Owner agrees | Pending | EXTERNAL | NOT_ASSESSED |
| Docs-only change does not break CI | GitHub CI on PR #19 at `a7f29d5` | Green | Lint, test and build; Backend schema tests; Integration tests (emulator): all success | INTEGRATED | PASS |
| No production code changed | `git diff --stat` | Markdown files only | Markdown files only | STATIC | PASS |

## Outstanding / next steps

- The owner to set the adoption assessment period (the plan says "until the first real family").
- Close the gaps in the plan, critical instances first: C2 and C1 (family isolation tests, already
  proposed), C6 (restore rehearsal), C3 (medicine semantics and invariants), secret scanning.
- Revisit the tier and the plan before any public release (R3).

## References

- https://github.com/alezenonos/assurance-framework-public (PRINCIPLES.md, AGENTS.md,
  methodology/baselines.md, methodology/decision-policy.md)

## Change log

- 2026-12-18: created.
