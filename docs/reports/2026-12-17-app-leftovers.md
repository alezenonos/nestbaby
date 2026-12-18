# Report: launcher icon and renderable preview

| | |
|---|---|
| Date created | 2026-12-17 |
| Last edited | 2026-12-17 |
| Author | Claude (Claude Code, cloud session) |
| Human partner | alezenonos |
| Status | Complete (pending CI on the PR) |
| Related | Branch `chore/launcher-icon-and-preview`. Deferred review minors 2 and 10 and the missing-icon Lint warning in `2026-12-16-repo-initialisation.md` |

## Task

Asked for next steps, the agent proposed three tasks; the human replied "Let's do 2 and 3 anyway".
Task 3 was: move the placeholder text into `strings.xml`, add `ui-tooling` so the `@Preview`
renders, and add a launcher icon.

## Context

The app had no launcher icon (an Android Lint warning), and the `@Preview` in `MainActivity.kt`
could not render because `ui-tooling` was not a dependency. The placeholder copy "Hello, …!" is
produced by `greeting()`, which is the subject of the repo's only unit test.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Placeholder copy in `strings.xml` | Move it now; leave it until the placeholder screen is replaced | Leave it | Moving it means `stringResource` in the composable and deleting `greeting()` and its test, the repo's only unit test, for a screen the first tracking feature replaces. Real screens will put copy in `strings.xml` from the start | Agent (flagged to the human) |
| `ui-tooling` scope | `implementation`; `debugImplementation` | `debugImplementation` | Only Android Studio's preview needs it; it stays out of release builds | Agent |
| Icon format | PNGs per density; adaptive vector icon | Adaptive vector icon in `mipmap-anydpi-v26` | `minSdk` is 26, so every supported device takes adaptive icons; one vector scales to all densities. Lint calls the `-v26` qualifier obsolete (ObsoleteSdkInt), but without it aapt2 cannot link `@mipmap/ic_launcher` (tried: `resource mipmap/ic_launcher not found`), so the qualifier stays and the warning is accepted | Agent |
| Icon artwork | Placeholder; commissioned design | Simple placeholder: a baby's head in a nest on a peach background, with a monochrome layer for themed icons | Clears the Lint warning and gives the app a recognisable icon until a real design exists | Agent |

## What was done

- `app/src/main/res/drawable/ic_launcher_foreground.xml` and `ic_launcher_monochrome.xml`: vector
  artwork inside the 66 dp safe zone.
- `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml` and `ic_launcher_round.xml`: adaptive icons
  with background, foreground and monochrome layers.
- `app/src/main/res/values/ic_launcher_background.xml`: the background colour.
- `AndroidManifest.xml`: `android:icon` and `android:roundIcon`.
- `gradle/libs.versions.toml` and `app/build.gradle.kts`: `ui-tooling` (version from the Compose
  BOM) as `debugImplementation`.

## Verification / evidence

- The icon artwork was rendered to PNG in a browser (same paths, circular mask) and checked by eye.
- Run on 2026-12-17 in a Linux cloud container (JDK 21.0.13). GitHub Actions has not run this
  change yet.

| Command or check | Result |
|---|---|
| `./gradlew clean ci` | `BUILD SUCCESSFUL`, 60 tasks; 1 unit test, 0 failures |
| Android Lint | 0 errors. `MissingApplicationIcon` is gone; one new warning, `ObsoleteSdkInt`, for the `-v26` folder (see Decisions) |
| Same build with `mipmap-anydpi` instead | Fails: `AAPT: error: resource mipmap/ic_launcher not found` |
| `:app:dependencies` | `ui-tooling` is on `debugRuntimeClasspath` and absent from `releaseRuntimeClasspath` |
| `unzip -l app-debug.apk` | Both adaptive icons and both vector drawables are in the APK |

Not checked: the icon on a real launcher, and the preview inside Android Studio.

## Outstanding / next steps

- Placeholder copy stays hardcoded (see Decisions).
- The icon is a placeholder; replace it when there is a brand design.

## References

- `docs/reports/2026-12-16-repo-initialisation.md`, Outstanding section.

## Change log

- 2026-12-17: created.
