# Report: harden CI and dependency updates

| | |
|---|---|
| Date created | 2026-12-17 |
| Last edited | 2026-12-17 |
| Author | Claude (Claude Code, cloud session) |
| Human partner | alezenonos |
| Status | Complete (pending CI on the PR) |
| Related | Branch `chore/ci-hardening`. Deferred review minors 5, 7, 8 and 9 and the CI-badge recommendation in `2026-12-16-repo-initialisation.md` |

## Task

Asked for next steps, the agent proposed three tasks; the human replied "Let's do 2 and 3 anyway".
Task 2 was: harden CI and dependency updates.

Restated: close the CI and dependency items the initialisation review deferred, without changing
what `./gradlew ci` checks.

## Context

CI runs `./gradlew ci` on `ubuntu-latest` with no timeout or concurrency group. Dependabot watches
GitHub Actions only, so the pinned Gradle plugins and libraries in `gradle/libs.versions.toml` get
no update PRs. No Java toolchain is declared, and the README claimed "17 or newer works" although
only JDK 21 was tested. The README also said CI runs on every push, but the workflow runs on pushes
to `main` and on pull requests.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Runner image | `ubuntu-latest`; `ubuntu-24.04` | `ubuntu-24.04` | A pinned image cannot change under the build without a visible diff | Agent |
| Job timeout | None (6 h default); 30 min | 30 min | A clean build takes minutes; a hung job should not burn hours | Agent |
| Concurrency | None; cancel everywhere; cancel on PRs only | Cancel superseded runs on PRs only; pushes keyed by commit SHA | Saves runner time on PRs. Keying pushes by SHA matters: with one group per branch, GitHub drops all but the newest pending run even without cancel-in-progress, so a quick series of pushes to `main` would skip commits (found in self-review) | Agent |
| Dependabot for Gradle | Separate PRs; one grouped weekly PR | One grouped weekly PR | Same policy as the Actions entry; CI gates the bumps | Agent |
| Java toolchain | None; `jvmToolchain(21)` with auto-provisioning; `jvmToolchain(21)` without | `jvmToolchain(21)`, no auto-provisioning plugin | Matches CI's JDK 21 and the only JDK tested. A provisioning plugin adds a dependency and a download host; JDK 21 is already required | Agent |

## What was done

- `.github/workflows/ci.yml`: `runs-on: ubuntu-24.04`, `timeout-minutes: 30`, a `concurrency`
  group per pull request (cancels superseded runs) and per commit for pushes.
- `.github/dependabot.yml`: a `gradle` entry, weekly, all updates grouped into one PR.
- `app/build.gradle.kts`: `kotlin { jvmToolchain(21) }`.
- `README.md`: CI badge; requirements say JDK 21 and explain the toolchain; the checks table says
  CI runs on pull requests and pushes to `main`.

## Verification / evidence

Run on 2026-12-17 in a Linux cloud container (JDK 21.0.13, Android SDK from the command-line
tools). GitHub Actions has not run this change yet.

| Command or check | Result |
|---|---|
| `./gradlew ci` on unchanged `main` (baseline) | `BUILD SUCCESSFUL` |
| `./gradlew clean ci` with this change | `BUILD SUCCESSFUL`, 60 tasks |
| Unit tests | 1 test, 0 failures |
| Android Lint | 0 errors; same two warnings as `main` (missing icon, newer version available) |
| `./gradlew javaToolchains` | Finds the installed JDK 21 for the declared toolchain |
| YAML parse of `ci.yml` and `dependabot.yml` | Both parse |

Not verified until the PR runs: the `ubuntu-24.04` image, the timeout and the concurrency group on
GitHub, and Dependabot accepting the `gradle` entry.

## Outstanding / next steps

- The other deferred minors (1, 2, 3, 4, 6, 10, 11, 12) are not part of this change. Minor 2 (the
  preview) is handled in the separate app-leftovers change.
- Gradle dependency verification and `retries=3` in the wrapper properties, both reviewer
  recommendations, are not done.

## References

- `docs/reports/2026-12-16-repo-initialisation.md`, Outstanding section.

## Change log

- 2026-12-17: created.
