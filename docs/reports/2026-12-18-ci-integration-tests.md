# Report: run integration tests on an emulator in CI

| | |
|---|---|
| Date created | 2026-12-18 |
| Last edited | 2026-12-18 |
| Author | Claude (Claude Code, cloud session) |
| Human partner | alezenonos |
| Status | Complete (verified on GitHub Actions) |
| Related | Branch `claude/project-thread-az1661-integration`, stacked on `claude/project-thread-az1661-tests` (PR #10). Third of three CI PRs |

## Task

The human asked for "unit tests, regression tests, integration tests as part of ci" and chose
"All three, as three PRs".

Restated for this PR: run tests against the real app on an Android device in CI, so that wiring
the JVM tests cannot see (the manifest, the activity, Compose on a real runtime) is checked too.

## Context

All tests ran on the JVM. The only on-device check was a manual emulator smoke test
(`2026-12-16-emulator-smoke-test.md`). There was no `androidTest` source set or test runner.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| How to get an emulator | `reactivecircus/android-emulator-runner` action; Gradle Managed Devices | Gradle Managed Devices | Defined in the build, so the same command works on a Mac and in CI; no third-party action | Agent |
| Device image | Google APIs; ATD (Automated Test Device) | `aosp-atd`, API 36, Pixel 6 | ATD is headless and trimmed for tests, so it boots faster. API 36 is the newest with an ATD image (target is 37) | Agent |
| Part of `./gradlew ci`? | Yes; separate job | Separate job | Needs KVM, which a developer machine may lack; keeps `ci` fast. Both jobs gate the PR | Agent |
| Test framework | JUnit 4 (AndroidJUnitRunner); JUnit 5 Android plugin | JUnit 4 | The Android runner and Compose test rules are JUnit 4; JUnit 5 on device needs a third-party plugin | Agent |
| First test | Several; one launch test | One: launching `MainActivity` shows "Hello, nestbaby!" | The app has one placeholder screen; feature tests follow the features | Agent |
| GPU | Host; SwiftShader | `swiftshader_indirect` in CI | Runners have no GPU | Agent |

## What was done

- `app/build.gradle.kts`: `testInstrumentationRunner`, a `pixel6Api36` managed device, and
  `androidTest` dependencies (Compose UI test, AndroidX Test) plus `ui-test-manifest` for debug.
- `gradle/libs.versions.toml`: AndroidX Test ext-junit 1.3.0 and runner 1.7.0; Compose test
  libraries from the existing BOM.
- `app/src/androidTest/.../MainActivityTest.kt`.
- `.github/workflows/ci.yml`: an `integration` job that enables KVM and runs
  `:app:pixel6Api36DebugAndroidTest`; reports uploaded on failure.
- `README.md`, `CLAUDE.md`: the command, layout and convention.

## Verification / evidence

Run on 2026-12-18 in a Linux cloud container (JDK 21.0.13, Gradle 9.9.4). This container has no
`/dev/kvm`, so the emulator could not run here.

| Command or check | Result |
|---|---|
| Test written first, `:app:compileDebugAndroidTestKotlin` | Fails: `Unresolved reference 'test'` (no test libraries) |
| After adding the dependencies, `:app:assembleDebugAndroidTest ci` | `BUILD SUCCESSFUL` |
| `:app:tasks --all` | Lists `pixel6Api36DebugAndroidTest` |
| YAML parse of `ci.yml` | Parses; jobs `ci` and `integration` |
| `integration` job on GitHub Actions, commit `8622d28` | Passed (6m 49s); emulator booted, tests ran on `pixel6Api36` |
| Same job with the expected text changed to "Hello, nobody!" (commit `284c62d`, then reverted) | Failed: `There were failing tests` in `pixel6Api36DebugAndroidTest` |
| CI build log for `8622d28` | Warned that `createAndroidComposeRule` is deprecated; switched to the `junit4.v2` API |

## Outstanding / next steps

- Add integration tests as features land (logging a feed, reminders).

## References

- `docs/reports/2026-12-16-emulator-smoke-test.md`.

## Change log

- 2026-12-18: created; CI results recorded.
