# Report: repo initialisation

| | |
|---|---|
| Date created | 2026-12-16 |
| Last edited | 2026-12-16 |
| Author | MiniMax-M4 (OpenCode) |
| Human partner | alezenonos |
| Status | Complete (working tree only; nothing committed) |
| Related | No branch, commits or PR. Design: `docs/superpowers/specs/2026-12-16-repo-initialisation-design.md`. Plan: `docs/superpowers/plans/2026-12-16-repo-initialisation.md` |

## Task

The human asked, in order: "can we initialise the repo?", then asked for a description of an existing
baby-tracking app, then "I will do a similar app for parents to keep track of food, nappies and medicine", then
"this would be an android app. initialise the readme files, use local ci and best practices as in
disciplined delivery".

Restated: initialise the nestbaby repository as an Android project with documentation, a local CI
command and the standards from the human's `disciplined-delivery` plugin.

## Context

The repository was empty apart from `.git`, on `main` with no commits, with a remote at
`github.com/alezenonos/nestbaby` that is also empty. The product is an Android app for mothers and
fathers to track a baby's food, nappies and medicine, narrower than full baby trackers; the human
stated on 2026-12-16 that both mothers and fathers use it. The product design (whether each parent
logs from their own phone, what is stored) has not been discussed yet.

The machine has JDK 21 and an Android SDK (platforms 35 and 37.0, build-tools 35.0.0 and 36.0.0).
Gradle was not installed. `disciplined-delivery` 0.2.2 is installed as a Claude Code plugin, not as
an OpenCode skill, so its `SKILL.md` was read from disk and followed.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Scope of the first increment | Docs and CI only; docs, CI and a minimal app; full product scaffold | Docs, CI and a minimal app | CI with nothing to run gates nothing; a full scaffold is speculative while the product design is open | Human |
| How to execute the plan | Inline in this session; subagent per task | Inline | The tasks build on each other's files | Human |
| Toolchain | AGP 8.x with `kotlin-android`; AGP 9.5.3 with built-in Kotlin | AGP 9.5.3, Gradle 9.9.4, Kotlin 2.5.0, Compose BOM 2026.12.00, JUnit Jupiter 5.14.5, ktlint-gradle 15.0.1 | Latest stable of each; AGP 9's DSL does not accept the `kotlin-android` plugin | Agent |
| `compileSdk` | 37 (as designed); 37.1; an older Compose BOM | 37.1 | Compose 1.13.1 from the pinned BOM refuses to build below API 37.1. 37.1 is a stable platform that AGP downloaded itself | Agent |
| `targetSdk`, `minSdk` | 37 / 26 | 37 / 26 | 26 covers Android 8.0 and later | Agent |
| Package and label | `com.alezenonos.nestbaby`, "Nest Baby" | As listed | Derived from the GitHub owner and repository name | Agent |
| Style and static analysis | ktlint plus Android Lint; add detekt; ktlint only | ktlint plus Android Lint | Enough to encode the style guide in the build; detekt can be added later | Agent |
| Compose function names | Disable the ktlint rule; ignore it for `@Composable` | `ktlint_function_naming_ignore_when_annotated_with = Composable` in `.editorconfig` | The rule rejects PascalCase composables and cannot auto-correct them; this is the exception the rule documents, not a silenced rule | Agent |
| Configuration cache | On (as planned); off | Off | With it on, `src/main/kotlin` (created after the configuration was cached) was not compiled: `compileDebugKotlin` reported NO-SOURCE and the test still failed on an unresolved reference. A silent "green build, missing code" is not worth the saving at this size | Agent |
| Order of work | Placeholder screen before the test (as planned); after the failing test | After the failing test | TDD: no production code before a failing test | Agent |
| Branch, commit, push | Create a branch and commit per task; leave uncommitted | Leave uncommitted on `main` | The repo's own rule is to ask before any git write, and there are no commits to protect | Agent (following the human's rule) |
| Backups and device transfer | Platform default (on); off | Off: `android:allowBackup="false"`, plus `data_extraction_rules.xml` and `backup_rules.xml` excluding every storage domain | The app will hold a child's health data, and the platform default sends it to cloud backup and device-to-device transfer. Found by the review; a deliberate backup design can reverse it | Agent (review fix) |
| ktlint engine version | The plugin's default; pinned | Pinned to 1.5.0 in the version catalog | The style gate should be a version someone reviewed, and the repo's rule is that every version is pinned | Agent (review fix) |
| Android SDK on the CI runner | Rely on AGP's download; an explicit `sdkmanager` step | Rely on AGP's download | AGP downloaded platform 37.1 here on a machine with no command-line tools, while an explicit step would rest on an untested assumption about the runner. The first push is the verification | Agent (review ruling) |

## What was done

- **Wrapper:** `gradlew`, `gradlew.bat`, `gradle/wrapper/` generated from the official Gradle 9.9.4
  distribution after verifying its SHA-256; the sum is pinned in `gradle-wrapper.properties`.
- **Build:** `settings.gradle.kts`, root `build.gradle.kts` (plugins and the `ci` task),
  `gradle.properties`, `gradle/libs.versions.toml` (the ktlint engine pinned to 1.5.0),
  `app/build.gradle.kts`, `.editorconfig`.
- **App:** `app/src/main/AndroidManifest.xml`, `res/values/strings.xml`, `res/values/themes.xml`,
  `MainActivity.kt` (placeholder screen), `Greeting.kt`, `ui/theme/Theme.kt`.
- **Backups:** `android:allowBackup="false"`, with `res/xml/data_extraction_rules.xml` (Android 12
  and higher) and `res/xml/backup_rules.xml` (Android 11 and lower) excluding every storage domain
  from cloud backup and device transfer.
- **Test:** `app/src/test/kotlin/com/alezenonos/nestbaby/GreetingTest.kt`.
- **CI:** `.github/workflows/ci.yml` (runs `./gradlew ci`; actions pinned by SHA),
  `.github/dependabot.yml` (weekly, grouped).
- **Docs:** `README.md`, `CLAUDE.md`, `CONTRIBUTING.md`, `.github/PULL_REQUEST_TEMPLATE.md`,
  `docs/reports/_TEMPLATE.md` (copied from the plugin), this report, and the design and plan under
  `docs/superpowers/`.
- **Hygiene:** `.gitignore` for Gradle, Android Studio, Kotlin, build outputs, signing keys and
  `local.properties`.
- **Review:** a fresh-context reviewer checked the whole change and found no critical issues, three
  important ones and twelve minor ones. Two important ones were fixed (backup defaults, ktlint
  pin). The third, that CI has never run, can only be closed by the first push. The minor ones are
  listed under Outstanding.

No git write was made.

## Verification / evidence

All of this was run locally on 2026-12-16. GitHub Actions has not run, because nothing was pushed.

| Command | Result |
|---|---|
| `ANDROID_HOME=... ./gradlew clean ci --no-build-cache` | `BUILD SUCCESSFUL in 7s`, 60 tasks executed, none from cache |
| `ANDROID_HOME=... ./gradlew clean ci`, then `./gradlew ci` | `BUILD SUCCESSFUL` both times |
| Unit tests (inside `ci`) | 1 test, 0 failures, 0 errors |
| Android Lint (inside `ci`) | 0 errors, 3 warnings (two "newer version available" for JUnit, one missing application icon) |
| ktlint (inside `ci`) | No violations |
| Test-first check | Before `Greeting.kt` existed: `BUILD FAILED`, `Unresolved reference 'greeting'`. After: test passes |
| `env -u ANDROID_HOME ./gradlew ci` | Fails with `SDK location not found`, the error the README names |
| `stat -f %Lp gradlew` | `755` |
| YAML parse of the workflow and Dependabot files | Parses |
| `git ls-remote` for the action tags | `v7.0.1` and `v6.3.0` resolve to the pinned SHAs |
| After the review fixes: `ANDROID_HOME=... ./gradlew clean ci --no-build-cache` | `BUILD SUCCESSFUL in 5s`, 60 tasks executed; the merged manifest carries `allowBackup="false"`, `dataExtractionRules` and `fullBackupContent`; both rule files are in the APK; ktlint resolves to 1.5.0; Android Lint back to 0 errors, 3 warnings |

## Outstanding / next steps

- **Product design has not started.** Who logs (one parent, or several caregivers), what is stored,
  and whether anything leaves the device are all open. That is the next brainstorm.
- **Nothing is committed.** Branch, commit, push and PR need the human's go-ahead.
- **CI has not run on GitHub.** The runner will need to download platform 37.1; AGP did that here,
  but it is unverified there.
- **The app has not been run.** No emulator or device launch was attempted, so the placeholder
  screen is verified to build, not to display.
- **No licence** has been chosen.
- **No launcher icon** (Android Lint warning).
- **JUnit 6.1.3 is available**; 5.14.5 was kept as the current JUnit 5 line. Android Lint flags both
  JUnit entries as outdated.
- **Configuration cache is off** for the reason in the decisions table. Worth revisiting when the
  behaviour with new source directories is understood.
- **Deferred review minors.** None of these was fixed; the human decides:
  1. The root `build.gradle.kts` and `settings.gradle.kts` are not linted; ktlint is applied to `:app` only.
  2. The `@Preview` cannot render: `ui-tooling` is not a dependency.
  3. `CLAUDE.md` says "Kotlin official style" while ktlint enforces its `ktlint_official` code style.
  4. `CLAUDE.md` and `CONTRIBUTING.md` give a macOS `ANDROID_HOME` path as the command that reproduces CI.
  5. The README says CI runs on "every push"; the workflow runs on pushes to `main` and on pull requests.
  6. The README layout omits the wrapper, `.gitignore`, the PR template, Dependabot and `docs/superpowers/`.
  7. The workflow has no `timeout-minutes`, no `concurrency` group, and uses the floating `ubuntu-latest`.
  8. Dependabot covers GitHub Actions only, not Gradle dependencies.
  9. No Java toolchain is declared, and the README's "17 or newer works" was tested only with JDK 21.
  10. The placeholder copy is hardcoded, not in `strings.xml`.
  11. The single test proves the pipeline, not behaviour; it has no edge cases.
  12. `gradle.properties` has no comment saying why the configuration cache is off.
- **Reviewer recommendations not acted on:** declare a Java toolchain and raise the daemon heap to
  4 GB; add Gradle dependency verification; set `retries=3` in the wrapper properties; add a CI
  badge once the workflow has run.
- **Cross-platform transfer to iOS** (Android 16 QPR2 and higher) is not covered by the backup
  rules. It needs a look when an iOS app exists.
- **Not in this increment, by design:** instrumented tests, a coverage gate, detekt, multiple
  modules, release signing.

## References

- Design: `docs/superpowers/specs/2026-12-16-repo-initialisation-design.md`
- Plan: `docs/superpowers/plans/2026-12-16-repo-initialisation.md`
- `disciplined-delivery` plugin 0.2.2 (local): skill, `CLAUDE.md`, `CONTRIBUTING.md`, PR template,
  report template
- Android Gradle plugin 9.0 release notes: <https://developer.android.com/build/releases/agp-9-0-0-release-notes>
- Migrate to built-in Kotlin: <https://developer.android.com/build/migrate-to-built-in-kotlin>
- ktlint-gradle changelog (built-in Kotlin support in 14.1.0): <https://github.com/JLLeitschuh/ktlint-gradle/blob/main/CHANGELOG.md>

## Change log

- 2026-12-16: created.
- 2026-12-16: review fixes (backup defaults, ktlint pin) and the users stated as mothers and fathers.
- 2026-12-18: the reference app's name removed at the human's request (repository docs name no
  reference app).
