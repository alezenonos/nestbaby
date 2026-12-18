# Report: product scope and architecture principles

| | |
|---|---|
| Date created | 2026-12-18 |
| Last edited | 2026-12-18 |
| Author | Claude (Claude Code, cloud session) |
| Human partner | alezenonos |
| Status | Complete |
| Related | Branch `docs/product-scope`; spec `docs/superpowers/specs/2026-12-18-product-scope.md` |

## Task

The human asked to go through the functionality of a reference app, decide what is in or out of
scope, and "bring only narrow scoped docs in the repo that include no [reference app] specific
references but rather a summary or general architectural decisions without naming vendors or
technologies".

Restated: write one short scope spec with first-release, later and out-of-scope lists, plus
technology-neutral architecture principles.

## Context

The repository had only the initialisation design. Product direction and a reference-app analysis
existed outside the repository. Decisions already made by the human: both parents log entries by
hand; each parent has an individual account and both see the same child; entries sync between
phones; priorities are feeding, nappies, health; milestones are the differentiating feature.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| What goes in the repository | Full analysis and reports; a narrow spec | One narrow spec and this report, with no reference-app, vendor or technology names | The human's instruction | Human |
| First-release scope | See the spec | Feeding, nappies, health (medicine, temperature, vaccines), milestones and memories, two-parent family, offline sync, timeline and today summary | Matches the stated priorities and the sync requirement while keeping the first release small | Agent proposal, confirmed by the human |
| Health scope | Medicine and temperature; plus vaccines | Medicine, temperature and vaccines | The human asked for health on the same lines as the reference app, which covers those three | Human |
| Multiple children | First release; later | One baby at first; a picker in settings later; the data model keyed by child now | The human's answer; keying by child is cheap now and expensive to retrofit | Human (keying: agent) |
| Carers | First release; later | Later | The human's answer | Human |
| Milestones | Guided age checklist; free-form memories; both | Free-form memories | The human's answer | Human |
| Feed entry | Manual only; live timer; both | Both | The human's answer | Human |
| Language and units | English or Greek; ml or oz | English only; metric; European date and time conventions; EU data location | The human's answer ("ml only and EU standards"); "EU standards" read as metric units, European formats and EU data protection and residency | Human (reading of "EU standards": agent) |
| Backend | Name one now; decide in its own design | Decide in its own design | No vendor names here, and the options need comparing against the access model | Human direction (earlier spec) |

## What was done

- Added `docs/superpowers/specs/2026-12-18-product-scope.md`.
- Added this report.

## Verification / evidence

- Searched the spec for the reference app's name and for vendor and technology names: none found.
- Documentation only: no code changed, so no build was needed beyond CI on the PR.

## Outstanding / next steps

- Open questions in the spec: backend and sync approach, sign-in methods, live-timer behaviour.
- Next design: backend and sync, compared against the shared-family access model.

## References

- `docs/superpowers/specs/2026-12-16-repo-initialisation-design.md`

## Change log

- 2026-12-18: created.
- 2026-12-18: updated with the human's scope answers.
