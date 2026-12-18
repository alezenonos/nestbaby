# nestbaby

[![CI](https://github.com/alezenonos/nestbaby/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/alezenonos/nestbaby/actions/workflows/ci.yml)

nestbaby is an Android app for mothers and fathers to keep track of a baby's food, nappies and
medicine. It is a clickable draft: Today, Timeline, Memories and Family tabs, a breastfeed timer,
and forms for breastfeeds, bottles, solids, nappies, medicine, temperature and vaccines. Tapping
an entry opens it to see who logged it and who last changed it, and to edit or delete it. It runs
over sample data held in memory: nothing is saved between runs yet, and there is no sign-in or
sync.

## Requirements

- JDK 21. The build declares a Java 21 toolchain, so Gradle uses an installed JDK 21 even when
  another JDK runs Gradle itself.
- Android SDK platform 37.1 and build-tools 36.0.0. The Android Gradle plugin downloads what is
  missing, as long as the SDK licences are accepted.
- The SDK location, in one of two ways: export `ANDROID_HOME`, or create `local.properties` with
  `sdk.dir=/path/to/Android/sdk` (Android Studio writes this file when it opens the project).
  Without it the build fails with `SDK location not found`.

## Getting started

Open the project in Android Studio and run the `app` configuration, or use the command line:

```bash
./gradlew assembleDebug    # builds app/build/outputs/apk/debug/app-debug.apk
./gradlew installDebug     # installs it on a connected device or emulator
```

To sign in and sync, the build needs the backend's address, its publishable key and the sync
service's address. Put them in `~/.gradle/gradle.properties` (never in the repo) as
`nestbaby.supabaseUrl`, `nestbaby.supabasePublishableKey` and `nestbaby.powersyncUrl`, or set the
environment variables `NESTBABY_SUPABASE_URL`, `NESTBABY_SUPABASE_PUBLISHABLE_KEY` and
`NESTBABY_POWERSYNC_URL`. Without them the app builds but cannot connect.

## Checks

`./gradlew ci` runs every Gradle check below in one go; run it before every push. To keep
pull-request checks fast, GitHub runs the lighter `ciQuick` and the schema tests on pull requests,
and the full `ci`, the schema tests, the emulator tests and the two-phone sync test on every push
to `main`. To run the full set on a branch
before merging, start the CI workflow by hand (Actions > CI > Run workflow).

`scripts/local-ci.sh` runs the same suites one by one on your machine, skips with a reason any it
cannot run there (no Postgres, no KVM, live services), and posts the results as one comment on the
branch's pull request: 🟢 passed, 🔴 failed, 🟠 skipped. Each run updates that comment, which names
the commit and says it is a local run, not GitHub CI. `--no-post` only prints the table.

| Command | What it checks |
|---|---|
| `./gradlew ci` | Every Gradle check below. GitHub Actions runs it on every push to `main` |
| `./gradlew ciQuick` | `ci` without mutation testing. GitHub Actions runs it on every pull request |
| `./gradlew :app:ktlintCheck` | Kotlin style, with ktlint |
| `./gradlew :app:ktlintFormat` | Fixes the style problems ktlint can fix |
| `./gradlew :app:detektMain :app:detektTest` | Code smells and complexity, with detekt (overrides in `config/detekt/detekt.yml`) |
| `./gradlew :app:lintDebug` | Android Lint; any warning fails the build |
| `./gradlew :app:testDebugUnitTest` | Unit tests (JUnit 5) |
| `./gradlew :app:koverVerifyDebug` | Fails if unit tests cover under 80% of non-UI lines (`:app:koverHtmlReportDebug` shows the gaps) |
| `./gradlew :app:pitestDebug` | Mutation testing: makes small changes to non-UI code and fails if the unit tests catch under 90% of them (report in `app/build/reports/pitest/debug/`) |
| `./gradlew :app:testDebugScreenshotTestDefaultTestSuite` | Screenshot regression tests: renders each `@PreviewTest` in `app/src/screenshotTest/` and compares it with the committed reference image |
| `./gradlew :app:updateDebugScreenshotTestDefaultTestSuite` | Re-records the reference images after an intended visual change; review the new PNGs in the diff |
| `./gradlew :app:assembleDebug` | The debug build |
| `supabase/tests/run.sh` | Backend schema tests: applies the migrations to a throwaway database on a local Postgres and checks the access rules. Not part of `ci`: CI runs it as a separate job. Needs Postgres client tools and a server you can create databases and roles on |
| `./gradlew :app:pixel6Api36DebugAndroidTest` | Integration tests in `app/src/androidTest/`, on an emulator Gradle creates and boots itself. Not part of `ci`: CI runs it as a separate job on pushes to `main` and hand-started runs. Needs hardware virtualisation (KVM on Linux). Skips the two-phone sync test |
| `./gradlew :app:pixel6Api36DebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.package=com.alezenonos.nestbaby.sync.e2e -Pandroid.testInstrumentationRunnerArguments.notPackage=com.alezenonos.nestbaby.none` plus the test-account arguments | Two-phone sync test against the real backend and sync service. Needs the backend settings above and two confirmed test accounts, passed as `-Pandroid.testInstrumentationRunnerArguments.syncTestEmailA=...` (and `syncTestPasswordA`, `syncTestEmailB`, `syncTestPasswordB`). CI runs it as the `sync-e2e` job on pushes to `main` and hand-started runs when the repository secrets are set, and skips it with a warning when they are not |

## Project layout

```
app/                       The Android application module
  src/main/                Manifest, resources and Kotlin sources
  src/test/                Unit tests
  src/androidTest/         Integration tests (run on a device or emulator)
  src/screenshotTest/      Screenshot tests (@PreviewTest composables)
  src/screenshotTestDefaultDebug/reference/  Reference images for them
config/detekt/             detekt rule overrides
gradle/libs.versions.toml  Every dependency and plugin version
build.gradle.kts           Root build file; defines the ci task
settings.gradle.kts        Modules and repositories
.editorconfig              ktlint settings
.github/workflows/ci.yml   CI: runs ./gradlew ci
supabase/migrations/       Backend database schema, applied in file-name order
supabase/tests/            Backend schema tests (run.sh)
scripts/local-ci.sh        Runs every suite locally and posts the results on the pull request
powersync/sync-config.yaml Which rows each signed-in phone downloads
docs/reports/              One report per task
CLAUDE.md                  Conventions for coding agents
CONTRIBUTING.md            How to contribute
```

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md): one branch per focused change, `./gradlew ci` green, a task
report, and the pull request template filled in.

## Licence

No licence has been chosen yet.
