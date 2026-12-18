# Report: add detekt, strict Android Lint and wrapper validation to CI

| | |
|---|---|
| Date created | 2026-12-18 |
| Last edited | 2026-12-18 |
| Author | Claude (Claude Code, cloud session) |
| Human partner | alezenonos |
| Status | Complete (pending CI on the PR) |
| Related | Branch `claude/project-thread-az1661`. First of three CI PRs (static analysis; coverage and screenshot regression tests; emulator integration tests) |

## Task

The human asked: "We should have unit tests, regression tests, integration tests as part of ci on
top of best practices ruff etc". The agent proposed three PRs and the human chose "All three, as
three PRs".

Restated for this PR: give the Kotlin code the kind of lint gate ruff gives Python code.

## Context

`./gradlew ci` ran ktlint (formatting), Android Lint (warnings allowed), JUnit 5 unit tests and the
debug build. Nothing checked code smells or complexity, an Android Lint warning did not fail the
build, and nothing checked that the committed Gradle wrapper JAR is genuine. The initialisation
report deferred detekt ("can be added later").

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Code-smell linter | None; detekt 1.23.x; detekt 2.0 alpha | detekt `2.0.0-alpha.8`, pinned | 1.23.x predates AGP 9's built-in Kotlin, which this repo uses with no `kotlin-android` plugin. detekt added built-in Kotlin support in 2.0.0-alpha.3; there is no stable 2.0 yet. Dependabot will offer the stable release | Agent |
| detekt tasks | `detekt` (no type resolution); `detektMain` + `detektTest` | `detektMain` + `detektTest` | Type resolution enables more rules and covers test code too | Agent |
| detekt config | Full generated config; defaults plus a short override file | Defaults plus `config/detekt/detekt.yml` with two overrides | Each override has its reason next to it; nothing is silenced to get green | Agent |
| `FunctionNaming` | Disable; ignore `@Composable` | Ignore `@Composable` | Same Compose exception ktlint already has in `.editorconfig` | Agent |
| `UnusedPrivateFunction` | Suppress per file; ignore `@Preview` | Ignore `@Preview` | Previews are called by Android Studio, not code; this fired on `GreetingPreview` | Agent |
| Android Lint strictness | Warnings allowed; `warningsAsErrors` | `warningsAsErrors = true` | Matches ruff's behaviour: any finding fails | Agent |
| Version-bump Lint checks | Keep; disable `GradleDependency`, `NewerVersionAvailable`, `AndroidGradlePluginVersion` | Disable | Dependabot owns version bumps; with warnings as errors these would turn CI red each time a library ships | Agent |
| `ObsoleteSdkInt` warning | Baseline it; fix it | Fix: `mipmap-anydpi-v26` renamed `mipmap-anydpi` | `minSdk` is 26, so the qualifier is redundant; a baseline would hide a real fix | Agent |
| Wrapper check | None; `gradle/actions/setup-gradle`; `gradle/actions/wrapper-validation` | `wrapper-validation` v6.5.0, pinned by SHA | Smallest change; the workflow keeps `setup-java`'s Gradle cache | Agent |

## What was done

- `gradle/libs.versions.toml`, `build.gradle.kts`, `app/build.gradle.kts`: the detekt plugin; `ci`
  now also depends on `:app:detektMain` and `:app:detektTest`; a `lint {}` block with
  `warningsAsErrors` and the three disabled version checks.
- `config/detekt/detekt.yml`: the two overrides above.
- `app/src/main/res/mipmap-anydpi-v26/` renamed `mipmap-anydpi/`.
- `.github/workflows/ci.yml`: a wrapper-validation step after checkout.
- `README.md`, `CLAUDE.md`: the checks table, layout and conventions mention detekt and strict Lint.

## Verification / evidence

Run on 2026-12-18 in a Linux cloud container (JDK 21.0.13, Android SDK command-line tools,
Gradle 9.9.4 from the wrapper). Maven Central answered some requests with HTTP 429 in this
container, so builds were retried until dependencies were cached; no build failed for another
reason.

| Command or check | Result |
|---|---|
| `./gradlew ci` on unchanged `main` (baseline) | `BUILD SUCCESSFUL` |
| `./gradlew ci` with this change | `BUILD SUCCESSFUL`, 92 tasks |
| A temporary file with five nested `if`s and magic numbers, `./gradlew :app:detekt` | Fails: `NestedBlockDepth`, 4 × `MagicNumber` (file then removed) |
| `detektMain` before the `@Preview` override | Fails: `UnusedPrivateFunction` on `GreetingPreview` |
| Folder renamed back to `mipmap-anydpi-v26`, `./gradlew :app:lintDebug` | Fails: `ObsoleteSdkInt` reported as an error |
| `git ls-remote https://github.com/gradle/actions` | `v6.5.0` resolves to `e8fca55a592a1b6a1217db26eec54c8faaf5aceb` |

Not verified until the PR runs: the wrapper-validation step on GitHub.

## Outstanding / next steps

- PR 2: coverage report with a threshold, and Compose screenshot regression tests.
- PR 3: instrumented integration tests on an emulator in CI.
- Move detekt to the stable 2.0.0 when it ships (Dependabot will propose it).

## References

- detekt 2.0.0 changelog (alpha.3 added AGP 9 built-in Kotlin support).
- `docs/reports/2026-12-16-repo-initialisation.md`, Decisions: detekt deferred.

## Change log

- 2026-12-18: created.
