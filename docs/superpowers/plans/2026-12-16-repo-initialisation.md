# Repo initialisation Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** An Android app skeleton (Kotlin, Jetpack Compose) with a placeholder screen and one unit test, documented and gated by a single CI command that runs the same locally and on GitHub Actions.

**Architecture:** One `:app` module built with AGP 9.5.3 and its built-in Kotlin support. A root Gradle task `ci` depends on the app's ktlint, Android Lint, unit-test and debug-build tasks. The GitHub Actions workflow runs only `./gradlew ci`.

**Tech Stack:** Kotlin 2.5.0, Jetpack Compose (BOM 2026.12.00), AGP 9.5.3, Gradle 9.9.4, JUnit Jupiter 5.14.5, ktlint-gradle 15.0.1, GitHub Actions.

**Spec:** `docs/superpowers/specs/2026-12-16-repo-initialisation-design.md`

## Global Constraints

- Versions are pinned exactly as in the spec's Decisions table: AGP 9.5.3, Gradle 9.9.4, Kotlin 2.5.0, Compose BOM 2026.12.00, ktlint-gradle 15.0.1, JUnit Jupiter 5.14.5, `junit-platform-launcher` 1.14.5. Do not use dynamic versions.
- Package: `com.alezenonos.nestbaby`. App label: `Nest Baby`. `compileSdk` 37.1, `targetSdk` 37, `minSdk` 26. Java source/target 17.
- No `org.jetbrains.kotlin.android` plugin: AGP 9's built-in Kotlin is used.
- No product features. The screen is a placeholder.
- Git writes need the human partner's go-ahead (disciplined delivery). Tasks end with a verification step; the working tree stays uncommitted.
- `local.properties` is never created or committed. Local runs export `ANDROID_HOME=$HOME/Library/Android/sdk`.
- Downloads go to `/private/var/folders/s5/nlm86dnj7075bksnpfsxg52w0000gn/T/opencode`.

## Review Focus

- **No SDK location on a fresh clone.** `./gradlew` fails with "SDK location not found". Task 4's README must name it and the fix; Task 5 step 2 confirms the error is the one the README describes.
- **ktlint formatting drift after edits.** Task 2 step 5 runs `ktlintFormat` followed by `ktlintCheck`, so the committed sources are already formatted.
- **Wrapper loses its executable bit.** Task 5 step 3 checks `gradlew` is mode 755.
- **Configuration cache problems with AGP 9.5 or ktlint-gradle 15.** Task 5 step 1 runs `ci` twice; if the second run reports configuration-cache problems, remove `org.gradle.configuration-cache=true` from `gradle.properties` and record it in the report.
- **GitHub runner without platform 37.** AGP downloads it itself. This cannot be tested locally; Task 5 step 4 records it as unverified.

---

### Task 1: Gradle project skeleton that builds

**Files:**
- Create: `gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar`, `gradle/wrapper/gradle-wrapper.properties`
- Create: `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `gradle/libs.versions.toml`
- Create: `app/build.gradle.kts`
- Create: `app/src/main/AndroidManifest.xml`, `app/src/main/res/values/strings.xml`, `app/src/main/res/values/themes.xml`
- Create: `app/src/main/kotlin/com/alezenonos/nestbaby/MainActivity.kt`, `app/src/main/kotlin/com/alezenonos/nestbaby/ui/theme/Theme.kt`

**Interfaces:**
- Produces: `com.alezenonos.nestbaby.ui.theme.NestBabyTheme(content: @Composable () -> Unit)`, used by `MainActivity`.
- Produces: `com.alezenonos.nestbaby.MainActivity`, a `ComponentActivity` that calls `enableEdgeToEdge()` and `setContent { NestBabyTheme { ... } }`, with a private `@Composable fun Greeting(name: String, modifier: Modifier = Modifier)` that shows a `Text` centred in a `Scaffold`. In this task the text is the literal `"Hello, $name!"`.

- [ ] **Step 1: Download Gradle 9.9.4 and verify its checksum**

```bash
cd /private/var/folders/s5/nlm86dnj7075bksnpfsxg52w0000gn/T/opencode
curl -fLO https://services.gradle.org/distributions/gradle-9.9.4-bin.zip
echo "b2e9488498a2495d12f499d55c9a16fc48b1961ef051d384e13276e333de9f9b  gradle-9.9.4-bin.zip" | shasum -a 256 -c -
unzip -q gradle-9.9.4-bin.zip
```

Expected: `gradle-9.9.4-bin.zip: OK`, and a `gradle-9.9.4/` directory.

- [ ] **Step 2: Generate the wrapper in the empty repository**

Run from the repository root, before any Gradle files exist:

```bash
/private/var/folders/s5/nlm86dnj7075bksnpfsxg52w0000gn/T/opencode/gradle-9.9.4/bin/gradle wrapper --gradle-version 9.9.4 --distribution-type bin
```

Then add this line to `gradle/wrapper/gradle-wrapper.properties`, after `distributionUrl`:

```properties
distributionSha256Sum=b2e9488498a2495d12f499d55c9a16fc48b1961ef051d384e13276e333de9f9b
```

Check: `gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar` and `gradle-wrapper.properties` exist, and `stat -f %Lp gradlew` prints `755`.

- [ ] **Step 3: Write `settings.gradle.kts`**

```kotlin
pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "nestbaby"
include(":app")
```

- [ ] **Step 4: Write `gradle.properties`**

```properties
org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8
org.gradle.caching=true
org.gradle.configuration-cache=true
kotlin.code.style=official
```

- [ ] **Step 5: Write `gradle/libs.versions.toml`**

```toml
[versions]
agp = "9.5.3"
kotlin = "2.5.0"
ktlintPlugin = "15.0.1"
composeBom = "2026.12.00"
coreKtx = "1.20.0"
activityCompose = "1.13.0"
junitJupiter = "5.14.5"
junitPlatform = "1.14.5"

[libraries]
androidx-core-ktx = { group = "androidx.core", name = "core-ktx", version.ref = "coreKtx" }
androidx-activity-compose = { group = "androidx.activity", name = "activity-compose", version.ref = "activityCompose" }
compose-bom = { group = "androidx.compose", name = "compose-bom", version.ref = "composeBom" }
compose-ui = { group = "androidx.compose.ui", name = "ui" }
compose-ui-graphics = { group = "androidx.compose.ui", name = "ui-graphics" }
compose-ui-tooling-preview = { group = "androidx.compose.ui", name = "ui-tooling-preview" }
compose-material3 = { group = "androidx.compose.material3", name = "material3" }
junit-jupiter = { group = "org.junit.jupiter", name = "junit-jupiter", version.ref = "junitJupiter" }
junit-platform-launcher = { group = "org.junit.platform", name = "junit-platform-launcher", version.ref = "junitPlatform" }

[plugins]
android-application = { id = "com.android.application", version.ref = "agp" }
kotlin-compose = { id = "org.jetbrains.kotlin.plugin.compose", version.ref = "kotlin" }
ktlint = { id = "org.jlleitschuh.gradle.ktlint", version.ref = "ktlintPlugin" }
```

- [ ] **Step 6: Write the root `build.gradle.kts`**

```kotlin
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ktlint) apply false
}
```

- [ ] **Step 7: Write `app/build.gradle.kts`**

```kotlin
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ktlint)
}

android {
    namespace = "com.alezenonos.nestbaby"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.alezenonos.nestbaby"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)

    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}
```

- [ ] **Step 8: Write the manifest and resources**

`app/src/main/AndroidManifest.xml`:

```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">

    <application
        android:label="@string/app_name"
        android:supportsRtl="true"
        android:theme="@style/Theme.NestBaby">
        <activity
            android:name=".MainActivity"
            android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
    </application>

</manifest>
```

`app/src/main/res/values/strings.xml`:

```xml
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <string name="app_name">Nest Baby</string>
</resources>
```

`app/src/main/res/values/themes.xml`:

```xml
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <style name="Theme.NestBaby" parent="android:Theme.Material.Light.NoActionBar" />
</resources>
```

- [ ] **Step 9: Write `Theme.kt` and `MainActivity.kt`**

`Theme.kt`: package `com.alezenonos.nestbaby.ui.theme`; `NestBabyTheme` wraps `MaterialTheme(content = content)` and carries a one-line KDoc saying it is the app's Material 3 theme.

`MainActivity.kt`: package `com.alezenonos.nestbaby`; `MainActivity` and the private `Greeting` composable as described in Interfaces, plus a `@Preview` of `Greeting`. Add a one-line KDoc on `MainActivity` saying it is the placeholder entry screen.

- [ ] **Step 10: Verify the skeleton builds**

```bash
ANDROID_HOME="$HOME/Library/Android/sdk" ./gradlew assembleDebug
```

Expected: `BUILD SUCCESSFUL`, and `app/build/outputs/apk/debug/app-debug.apk` exists. The first run downloads Gradle, AGP and dependencies, so it takes several minutes.

---

### Task 2: First tested unit, test-first

**Files:**
- Create: `app/src/test/kotlin/com/alezenonos/nestbaby/GreetingTest.kt`
- Create: `app/src/main/kotlin/com/alezenonos/nestbaby/Greeting.kt`
- Modify: `app/src/main/kotlin/com/alezenonos/nestbaby/MainActivity.kt`

**Interfaces:**
- Consumes: nothing from Task 1 except the module layout and the `Greeting` composable in `MainActivity.kt`.
- Produces: `fun greeting(name: String): String` in package `com.alezenonos.nestbaby`. `MainActivity`'s `Greeting` composable calls it to build the text it shows.

- [ ] **Step 1: Write the failing test**

`app/src/test/kotlin/com/alezenonos/nestbaby/GreetingTest.kt`:

```kotlin
package com.alezenonos.nestbaby

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class GreetingTest {
    @Test
    fun `greets the given name`() {
        assertEquals("Hello, nestbaby!", greeting("nestbaby"))
    }
}
```

- [ ] **Step 2: Run the test to verify it fails**

```bash
ANDROID_HOME="$HOME/Library/Android/sdk" ./gradlew :app:testDebugUnitTest
```

Expected: FAIL. The Kotlin compilation of the test source fails with an unresolved reference to `greeting`.

- [ ] **Step 3: Implement `greeting`**

`Greeting.kt`: package `com.alezenonos.nestbaby`; the function returns the string the test expects, in one expression. KDoc says it is placeholder copy for the first screen, to be replaced once the product design lands.

- [ ] **Step 4: Make the screen use it**

In `MainActivity.kt`, change the `Text` in `Greeting` to show `greeting(name)` instead of the literal.

- [ ] **Step 5: Run the test to verify it passes**

```bash
ANDROID_HOME="$HOME/Library/Android/sdk" ./gradlew :app:testDebugUnitTest
```

Expected: `BUILD SUCCESSFUL`, one test run, zero failures.

- [ ] **Step 6: Format and run the style and lint checks**

```bash
ANDROID_HOME="$HOME/Library/Android/sdk" ./gradlew :app:ktlintFormat :app:ktlintCheck :app:lintDebug
```

Expected: `BUILD SUCCESSFUL`. If `ktlintFormat` changed any file, run Step 5 again.

---

### Task 3: The `ci` task, GitHub Actions and Dependabot

**Files:**
- Modify: `build.gradle.kts`
- Create: `.github/workflows/ci.yml`
- Create: `.github/dependabot.yml`

**Interfaces:**
- Produces: the root Gradle task `ci`, which every later task and the README refer to.

- [ ] **Step 1: Add the `ci` task to the root `build.gradle.kts`**

Append below the `plugins` block:

```kotlin
tasks.register("ci") {
    group = "verification"
    description = "Runs every check CI runs: ktlint, Android Lint, unit tests and the debug build."
    dependsOn(":app:ktlintCheck", ":app:lintDebug", ":app:testDebugUnitTest", ":app:assembleDebug")
}
```

- [ ] **Step 2: Write `.github/workflows/ci.yml`**

```yaml
name: CI

on:
  push:
    branches: [main]
  pull_request:

permissions:
  contents: read

jobs:
  ci:
    name: Lint, test and build
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@3d3c42e5aac5ba805825da76410c181273ba90b1 # v7.0.1
      - uses: actions/setup-java@d1374f8ac74474200d16ef8ecee22c7ae7a51880 # v6.3.0
        with:
          distribution: temurin
          java-version: "21"
          cache: gradle
      - name: Run the CI checks
        run: ./gradlew ci
```

- [ ] **Step 3: Write `.github/dependabot.yml`**

```yaml
version: 2
updates:
  # Keep the SHA-pinned GitHub Actions current. Group every action bump into one
  # weekly PR (instead of one PR per action) to cut review churn; CI gates the
  # bumps, including majors.
  - package-ecosystem: github-actions
    directory: "/"
    schedule:
      interval: weekly
    open-pull-requests-limit: 5
    groups:
      github-actions:
        patterns: ["*"]
```

- [ ] **Step 4: Verify the task, the YAML and the pinned SHAs**

```bash
ANDROID_HOME="$HOME/Library/Android/sdk" ./gradlew ci
ruby -ryaml -e 'YAML.load_file(".github/workflows/ci.yml"); YAML.load_file(".github/dependabot.yml"); puts "yaml ok"'
git ls-remote https://github.com/actions/checkout refs/tags/v7.0.1
git ls-remote https://github.com/actions/setup-java refs/tags/v6.3.0
```

Expected: `BUILD SUCCESSFUL`; `yaml ok`; the two SHAs start with `3d3c42e5` and `d1374f8a`. If a tag resolves to a different commit, use the commit the tag points at and keep the `# vX.Y.Z` comment.

---

### Task 4: Documentation and repository hygiene

**Files:**
- Create: `README.md`, `CLAUDE.md`, `CONTRIBUTING.md`, `.gitignore`
- Create: `.github/PULL_REQUEST_TEMPLATE.md`
- Create: `docs/reports/_TEMPLATE.md`

**Interfaces:**
- Consumes: the `ci` task from Task 3 and the file layout from Tasks 1 to 3.
- Produces: nothing other tasks import.

- [ ] **Step 1: Write `.gitignore`**

Ignore at least: `.gradle/`, `build/`, `app/build/`, `local.properties`, `.idea/`, `*.iml`, `.kotlin/`, `captures/`, `*.apk`, `*.aab`, `*.jks`, `*.keystore`, `.DS_Store`.

- [ ] **Step 2: Write `README.md`**

Sections, in this order, with no placeholder text:

1. Title and one paragraph: what nestbaby is (Android app for parents to track a baby's food, nappies and medicine) and its status (early skeleton, no features yet).
2. Requirements: JDK 21 (17 or newer works), Android SDK platform 37.1 and build-tools 36.0.0, and `ANDROID_HOME` set or a `local.properties` with `sdk.dir`. Name the "SDK location not found" error and its fix.
3. Getting started: open in Android Studio, or `./gradlew assembleDebug` and `./gradlew installDebug`.
4. Checks: `./gradlew ci` is the exact command CI runs. A table of the individual commands: `:app:ktlintCheck`, `:app:ktlintFormat`, `:app:lintDebug`, `:app:testDebugUnitTest`, `:app:assembleDebug`.
5. Project layout: a tree of the top-level files and directories with one line each.
6. Contributing: link to `CONTRIBUTING.md`.
7. Licence: state that none has been chosen yet.

- [ ] **Step 3: Write `CLAUDE.md`**

Sections: what this repo is; how to work here (follow disciplined delivery: small focused changes, test-first, verify with `./gradlew ci`, stop and ask before any git write, run `code-review-skill` over the diff before a PR, one task report under `docs/reports/`); the commands that reproduce CI; conventions (Kotlin official style enforced by ktlint, KDoc on public API that is not self-evident, docs updated in the same change); working principles after Karpathy (think before coding, simplicity first, surgical changes, goal-driven execution), attributed as in the disciplined-delivery plugin.

- [ ] **Step 4: Write `CONTRIBUTING.md`**

Adapted from the disciplined-delivery plugin's own `CONTRIBUTING.md`: the rules and where they live (the disciplined-delivery skill at <https://github.com/alezenonos/disciplined-delivery>, `CLAUDE.md`, the PR template); before you open a PR (one branch = one focused change, `./gradlew ci` green, `code-review-skill` over the diff, a task report, the PR template filled honestly, CI green on the branch). Drop the plugin-specific sections on skills, evals and releasing.

- [ ] **Step 5: Write `.github/PULL_REQUEST_TEMPLATE.md`**

Adapted from the plugin's template, keeping: who is submitting (model, harness, plugins, human reviewer), what problem, what the PR changes, alternatives considered, unrelated changes, existing PRs, environment tested, rigor (tested adversarially), and the human-review checkbox. Drop the plugin-specific sections.

- [ ] **Step 6: Write `docs/reports/_TEMPLATE.md`**

Copy the plugin's `docs/reports/_TEMPLATE.md` unchanged.

- [ ] **Step 7: Verify the docs**

```bash
grep -ohE '\]\(([^)#]+)' README.md CLAUDE.md CONTRIBUTING.md .github/PULL_REQUEST_TEMPLATE.md | sed -E 's/^\]\(//' | sort -u
```

Expected: every relative path listed exists in the repository (check each with `test -e`). No `TODO`, `TBD` or placeholder text in any of the files.

---

### Task 5: Clean verification and task report

**Files:**
- Create: `docs/reports/2026-12-16-repo-initialisation.md`

**Interfaces:**
- Consumes: everything from Tasks 1 to 4.
- Produces: the task report, and the hand-off to the human partner.

- [ ] **Step 1: Run the full pipeline twice from a clean state**

```bash
ANDROID_HOME="$HOME/Library/Android/sdk" ./gradlew clean ci
ANDROID_HOME="$HOME/Library/Android/sdk" ./gradlew ci
```

Expected: `BUILD SUCCESSFUL` both times, and the second run reports no configuration-cache problems. If it does, remove `org.gradle.configuration-cache=true` from `gradle.properties` and record that in the report.

- [ ] **Step 2: Confirm the missing-SDK failure matches the README**

```bash
env -u ANDROID_HOME ./gradlew ci
```

Expected: FAIL with "SDK location not found". The README's Requirements section names this error and its fix. If the failure is something else, fix the README to match what actually happens.

- [ ] **Step 3: Check the wrapper's mode**

```bash
stat -f %Lp gradlew
```

Expected: `755`.

- [ ] **Step 4: Write the task report**

Fill `docs/reports/_TEMPLATE.md` as `docs/reports/2026-12-16-repo-initialisation.md`: the task in the human's words, the context, the decisions table (including that the human chose the "docs, CI and a minimal app" approach and that the rest are the agent's calls), what was done, the evidence actually run (local only; CI on GitHub has not run), and outstanding items (product design not started; no licence; no launcher icon; no instrumented tests; no coverage gate; GitHub runner SDK download unverified; no git writes made).

- [ ] **Step 5: Stop and hand over**

Summarise what is in the working tree and ask the human partner before any git write (branch, commit, push, PR).
