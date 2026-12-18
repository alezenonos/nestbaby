# Repo initialisation: design

| | |
|---|---|
| Created | 2026-12-16 |
| Last edited | 2026-12-16 |
| Status | Approved (approach chosen by the human partner on 2026-12-16) |

## Intent

nestbaby will be an Android app for mothers and fathers to keep track of a baby's food, nappies and
medicine. It is
narrower than full baby trackers, which also cover sleep, growth, pregnancy and more. The repository is
empty, so this first increment creates the project skeleton, the documentation and the CI pipeline. Its
job is to make every later change small, tested and gated.

## Goals

- A buildable Android app skeleton in Kotlin and Jetpack Compose, with one placeholder screen and one
  unit test.
- One local command, `./gradlew ci`, that runs exactly what GitHub Actions runs: ktlint, Android Lint,
  unit tests and the debug build.
- The disciplined-delivery standards in place from the start: a README with the exact commands CI runs,
  `CLAUDE.md`, `CONTRIBUTING.md`, the PR template, the `docs/reports/` template, SHA-pinned actions
  and Dependabot for them.

## Non-goals

- No product features: no food, nappy or medicine logging, no data layer, no accounts or sync. The
  product design is a separate brainstorm and is not settled.
- No instrumented tests, no release signing, no multi-module split, no coverage gate.

## Constraints

- Android only.
- What this machine has: JDK 21, Android SDK platforms 35 and 37.0, build-tools 35.0.0 and 36.0.0. Gradle
  is not installed, so the wrapper is generated from the official distribution.
- Git writes (branch, commit, push, PR) need the human partner's go-ahead, per disciplined delivery.

## Approaches

| Approach | Trade-off | Outcome |
|---|---|---|
| Docs and CI config only | CI has nothing to run, so it gates nothing | Rejected |
| Docs, CI and a minimal app | Every check CI runs is real from the first commit | **Chosen** |
| Full product scaffold (modules, database, DI) | Speculative while the product design is open | Rejected for now |

## Decisions

These are the agent's calls. They are listed so they can be corrected; none was decided by the human
partner.

| Decision | Choice | Why |
|---|---|---|
| Android Gradle plugin | 9.5.3, with built-in Kotlin (no `kotlin-android` plugin) | Latest stable; the `kotlin-android` plugin is incompatible with the AGP 9 DSL |
| Gradle | 9.9.4 wrapper, `bin` distribution, SHA-256 verified | Latest stable, above AGP 9.5's minimum of 9.6.0 |
| Kotlin | 2.5.0, via `org.jetbrains.kotlin.plugin.compose` | Latest stable; declaring a Kotlin plugin in the root `plugins` block aligns the Kotlin Gradle plugin to it |
| Compose | BOM 2026.12.00 | Latest stable |
| Java | Source and target 17, run on JDK 21 | AGP 9.5's minimum is 17; 21 is what the machine has |
| SDK levels | `compileSdk` 37.1, `targetSdk` 37, `minSdk` 26 | Compose 1.13.1 (BOM 2026.12.00) requires compiling against API 37.1 or later; AGP downloads that platform itself. 26 covers Android 8.0 and later |
| Package | namespace and applicationId `com.alezenonos.nestbaby`, label "Nest Baby" | Derived from the GitHub owner and repo name |
| Dependencies | Version catalog in `gradle/libs.versions.toml` | One place for versions |
| Unit tests | JUnit Jupiter 5.14.5 | Current JUnit 5 line |
| Style | ktlint via ktlint-gradle 15.0.1 (engine 1.5.0), plus Android Lint | Encodes the Kotlin style guide in the build; no detekt yet |
| CI | GitHub Actions running `./gradlew ci`; actions pinned by SHA; Dependabot for actions | Same command locally and in CI, so "reproduce CI locally" is one line |
| Local CI | The `./gradlew ci` Gradle task | No second script to drift; no git hooks in this increment |
| Backups and device transfer | Off by default: `android:allowBackup="false"`, plus rule files excluding every storage domain | The app will hold a child's health data, and the platform default backs it up to the cloud and copies it device to device |

## What's left to the builder

Exact file contents, wrapper generation, the placeholder screen and its test, and the verification that
`./gradlew ci` is green from a clean checkout.

## Change log

- 2026-12-16: created.
- 2026-12-16: `compileSdk` changed from 37 to 37.1 during implementation; Compose 1.13.1 does not build below it.
- 2026-12-16: the users are stated as mothers and fathers.
- 2026-12-16: after the review, backups and device transfer were switched off in the manifest, and the ktlint engine was pinned to 1.5.0.
