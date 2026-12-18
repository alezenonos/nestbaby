# Report: add coverage verification and screenshot regression tests to CI

| | |
|---|---|
| Date created | 2026-12-18 |
| Last edited | 2026-12-18 |
| Author | Claude (Claude Code, cloud session) |
| Human partner | alezenonos |
| Status | Complete (pending CI on the PR) |
| Related | Branch `claude/project-thread-az1661-tests`, stacked on `claude/project-thread-az1661` (PR #9). Second of three CI PRs |

## Task

The human asked for "unit tests, regression tests, integration tests as part of ci on top of best
practices ruff etc" and chose "All three, as three PRs".

Restated for this PR: make CI enforce that unit tests actually cover the logic, and catch
unintended visual changes (regressions) in Compose screens.

## Context

CI ran JUnit 5 unit tests but measured no coverage, so a PR could add untested logic and stay
green. Nothing checked what screens look like. The app has one placeholder screen (`Greeting`).

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Coverage tool | AGP's JaCoCo plus a hand-written verification task; Kover | Kover 0.9.11 | Built-in verification rules and filters; supports AGP 9 built-in Kotlin since 0.9.4 | Agent |
| Coverage scope | All code; non-UI code | Non-UI: excludes `@Composable`, `MainActivity`, Compose singletons, `ui.theme` | UI is checked by screenshot tests; counting it would push people to write hollow UI unit tests | Agent |
| Threshold | 70; 80; 90 | 80% of lines | A common bar that leaves room for trivial glue; current coverage is 100% | Agent |
| Screenshot tool | Paparazzi; Roborazzi (needs Robolectric and JUnit 4); Google's standalone screenshot plugin; AGP test suites | AGP test suites with engine `0.0.1-alpha18` | Google marks the standalone plugin unmaintained and recommends test suites from AGP 9.5, which this repo uses. No extra test runner. Experimental, so it is pinned and flagged in `gradle.properties` | Agent |
| `Greeting` visibility | Keep private and test only the preview; make it `internal` | `internal` | The screenshot source set cannot call a private composable | Agent |
| Regression-test practice | Tooling only; also a written rule | Also a rule in `CLAUDE.md` | "Regression tests" covers bug fixes as well as visuals: a fix starts with a test that reproduces the bug | Agent |
| Reports on failure | None; upload `app/build/reports/` | Upload on failure, kept 14 days | A screenshot diff or coverage gap is hard to act on without the report | Agent |

## What was done

- `gradle/libs.versions.toml`, `build.gradle.kts`, `app/build.gradle.kts`: the Kover plugin with
  filters and an 80% rule; a `screenshotTest` suite on the debug variant; `ci` also runs
  `:app:koverVerifyDebug` and `:app:testDebugScreenshotTestDefaultTestSuite`.
- `gradle.properties`: the two experimental flags the test suite needs.
- `app/src/screenshotTest/.../GreetingScreenshotTest.kt` and its reference PNG in
  `app/src/screenshotTestDefaultDebug/reference/`.
- `MainActivity.kt`: `Greeting` is `internal`, with KDoc.
- `.github/workflows/ci.yml`: uploads `app/build/reports/` when the job fails.
- `README.md`, `CLAUDE.md`: commands, layout, coverage and screenshot conventions.

## Verification / evidence

Run on 2026-12-18 in a Linux cloud container (JDK 21.0.13, Gradle 9.9.4). Maven Central
answered some requests with HTTP 429 here, so builds were retried until dependencies were cached.

| Command or check | Result |
|---|---|
| Screenshot test written first, `testDebugScreenshotTestDefaultTestSuite` | Fails to compile: `Greeting` is private |
| After making `Greeting` internal, same task | Fails: reference image missing |
| `updateDebugScreenshotTestDefaultTestSuite`, then the test task | Reference recorded (inspected: "Hello, nestbaby!" centred); test passes |
| Text style changed from `headlineMedium` to `headlineSmall`, test task | Fails: `Image does not match. (0.54% difference)` (change reverted) |
| A temporary untested function, `koverVerifyDebug` | Fails: `lines covered percentage is 16.666700, but expected minimum is 80` (file removed) |
| `./gradlew ci :app:koverLogDebug` | `BUILD SUCCESSFUL`; line coverage 100% |
| YAML parse of `ci.yml` | Parses |
| `git ls-remote` for `actions/upload-artifact` | `v7.0.2` resolves to `cf430e030ddbb5b0abf93d22962f4752f3646cd9` |

Not verified until the PR runs: that the reference image rendered here matches the render on the
GitHub runner (both are Linux with the same layoutlib, so a mismatch is unlikely; if it happens,
re-record from the CI report). References recorded on macOS may differ slightly from Linux.

## Outstanding / next steps

- PR 3: instrumented integration tests on an emulator in CI.
- Move the screenshot engine off alpha when Google ships a stable release.

## References

- Android Developers, "Screenshot testing with test suites" (last updated 2026-11-13).
- Kover changelog, 0.9.4 and 0.9.5 (AGP 9 support).

## Change log

- 2026-12-18: created.
