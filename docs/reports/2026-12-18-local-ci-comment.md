# Report: post local check results on the pull request

| | |
|---|---|
| Date created | 2026-12-18 |
| Last edited | 2026-12-18 |
| Author | Claude (Claude Code, cloud session) |
| Human partner | Alexandros |
| Status | Complete; awaiting the owner's review |
| Related | Branch `claude/project-thread-a3y895` |

## Task

Alexandros: "Local ci should post on the PR what ran and its status e.g. if passed green, if not
red, if skipped orange or something".

Restated: since pull requests on GitHub now run only the quick checks, show on each PR which
suites were run locally, on which commit, and with what result.

## Context

PR 23 split CI: pull requests run `ciQuick` and the schema tests; mutation, emulator and two-phone
sync tests run on `main`. Agents run `./gradlew ci` locally before pushing, but nothing on the PR
showed it. The "pre-release test battery" thread is building a separate, tag-triggered release
gate that reads test results; this script is for everyday PRs and does not feed that gate.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Show results on the PR | Comment; commit status; check run | One comment, updated in place | A status or check run from a laptop would look like CI evidence; GitHub refuses check-run writes from here anyway. One comment avoids clutter | Agent |
| Colours | Text; emoji | 🟢 passed, 🔴 failed, 🟠 skipped | GitHub comments cannot colour text; emoji render everywhere. Matches the ask | Human (colours), agent (emoji) |
| Granularity | One `./gradlew ci` run; one run per suite | One per suite | Shows which suite failed, and lets later suites still run after a failure | Agent |
| Suites the machine cannot run | Omit; fail; skip with reason | Skip with reason | Missing evidence is not a pass, so it must show, but a laptop without Postgres should not report a failure | Agent |
| Two-phone sync | Run when secrets are set; always skip locally | Always skip locally | It uses the live services and needs test-account secrets; GitHub runs it on main | Agent |
| Evidence binding | Commit only; commit plus dirty flag | Commit, time, and a warning when the tree has uncommitted or untracked changes | Results from a dirty tree may not match the pushed commit (framework: evidence bound to a commit) | Agent |
| Language | Gradle task; bash | bash | Needs `gh`, `pg_isready` and per-suite exit codes; no app code | Agent |

## What was done

- `scripts/local-ci.sh`: runs ktlint, detekt, Lint, unit tests, Kover, PIT, screenshot tests and
  the debug build one at a time; the schema tests if Postgres answers; the emulator tests if KVM
  (or macOS) is available; always lists the two-phone sync test as skipped. Writes logs to
  `build/local-ci/`, prints the table, posts or updates the comment marked
  `<!-- nestbaby-local-ci -->` on the branch's open PR, and exits non-zero if any suite failed.
- `README.md`, `CLAUDE.md`, `CONTRIBUTING.md`: run the script before every push.

## Verification / evidence

All local, in a cloud container (no Postgres server running, no KVM).

| Check | Status | Evidence class | Result |
|-------|--------|----------------|--------|
| Clean run, `--no-post` | PASS | ISOLATED | Eight suites 🟢, schema/emulator/sync 🟠 with reasons, exit 0 |
| A ktlint violation added to a test file | PASS | ISOLATED | ktlint and detekt 🔴, summary 🔴, exit 1; file removed afterwards |
| Posting and updating the comment on this PR | See PR | INTEGRATED | Recorded in the PR description once run |
| Schema tests path when Postgres answers | NOT_ASSESSED | | No Postgres server here |
| Emulator path, and macOS | NOT_ASSESSED | | No KVM here; no Mac |

## Outstanding / next steps

- On a Mac the emulator tests run by default and take several minutes.
- Nothing forces the script to run; it is a convention in CLAUDE.md and CONTRIBUTING.md.

## Change log

- 2026-12-18: created.
