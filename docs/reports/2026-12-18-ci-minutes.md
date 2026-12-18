# Report: run the costly CI checks only on main

| | |
|---|---|
| Date created | 2026-12-18 |
| Last edited | 2026-12-18 |
| Author | Claude (Claude Code, cloud session) |
| Human partner | Alexandros |
| Status | Complete locally; CI cannot run until Actions minutes are available |
| Related | Branch `claude/project-thread-a3y895`, based on main at `9c4f823` |

## Task

Alexandros asked: "Are we using local ci? How come we spent all GitHub actions minutes?" Of the
options offered, he agreed to running the emulator and mutation checks only on main, with lint and
unit tests still on every push, plus a spending limit he sets himself.

Restated: cut Actions minutes per pull request without dropping any check from main.

## Context

Every pull request push ran three jobs: `./gradlew ci` (including PIT mutation testing), the
emulator tests (boots an Android emulator) and the backend schema tests. About 15 PRs on
2026-12-18, most pushed several times, used up the 2,000 free minutes of a private repo.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Approach | Make the repo public; run costly checks on main only; spending limit | Costly checks on main only, plus a spending limit | Keeps the code private | Human |
| What pull requests skip | Emulator; mutation; schema tests | Emulator and mutation | The two named in the agreed option. The schema tests take about a minute and guard the access rules (critical instance C2), so they stay on every PR | Human (option), agent (schema tests) |
| How the Gradle side splits | Make `ci` lighter; add a lighter task | New `ciQuick`; `ci` = `ciQuick` + `pitestDebug` | `./gradlew ci` stays the full local check agents run before every push, so nothing is lost locally, where it costs no minutes | Agent |
| Full checks on a branch before merge | None; label trigger; `workflow_dispatch` | `workflow_dispatch` (Run workflow button) | Lets the owner get emulator results for a risky change before merging, with no extra config | Agent |
| Skip docs-only pushes (`paths-ignore`) | Add; leave | Leave, suggest | Not in the agreed option | Agent |

## What was done

- `build.gradle.kts`: `ciQuick` task; `ci` now depends on it plus `:app:pitestDebug`.
- `.github/workflows/ci.yml`: `workflow_dispatch` trigger; the `ci` job runs `ciQuick` on pull
  requests and `ci` otherwise; the `integration` job is skipped on pull requests.
- `README.md`, `CLAUDE.md`: what runs where, and when to start the workflow by hand.
- `docs/assurance/assessment-plan.md`: L6-GATE-01 row records the new gap.

## Verification / evidence

Local, in a cloud container (no KVM, so the emulator job itself was not run).

| Check | Result |
|-------|--------|
| `actionlint .github/workflows/ci.yml` (v1.7.7) | No findings |
| `./gradlew ciQuick --dry-run` | Task graph has no `pitestDebug` |
| `./gradlew ci` | `BUILD SUCCESSFUL`; runs `pitestDebug` (test strength 93%), `ciQuick` and `ci` |
| GitHub Actions | Not run: the account is out of minutes |

## Outstanding / next steps

- Main can now turn red after a merge on an emulator or mutation failure that the PR never ran.
  Mitigation: run `./gradlew ci` locally (agents do), and start the workflow by hand on branches
  that change screens or device behaviour.
- The first run of the new workflow (on the next PR and on main) is the real check of the event
  conditions.
- Further savings not done: skip runs for docs-only changes; Dependabot already groups bumps
  into one weekly PR per ecosystem.
- Spending limit: Alexandros sets it in GitHub billing.

## References

- <https://docs.github.com/en/actions/writing-workflows/choosing-when-your-workflow-runs/events-that-trigger-workflows#workflow_dispatch>

## Change log

- 2026-12-18: created.
