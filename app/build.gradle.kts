plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ktlint)
    alias(libs.plugins.detekt)
    alias(libs.plugins.kover)
    alias(libs.plugins.pitest)
}

android {
    namespace = "com.alezenonos.nestbaby"
    compileSdk {
        version =
            release(37) {
                minorApiLevel = 1
            }
    }

    defaultConfig {
        applicationId = "com.alezenonos.nestbaby"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        // An emulator Gradle creates and boots itself, so integration tests run the same way
        // locally and in CI: ./gradlew :app:pixel6Api36DebugAndroidTest
        managedDevices {
            localDevices {
                create("pixel6Api36") {
                    device = "Pixel 6"
                    apiLevel = 36
                    // Automated Test Device image: headless and trimmed for faster tests.
                    systemImageSource = "aosp-atd"
                }
            }
        }

        // Renders @PreviewTest composables in src/screenshotTest and compares them with the
        // committed reference images, so an unintended visual change fails CI.
        screenshotTests.create("screenshotTest") {
            engineVersion = libs.versions.screenshot.get()
            targetVariants.add("debug")
            dependencies {
                implementation(libs.compose.ui.tooling)
                implementation(libs.screenshot.validation.api)
            }
        }
    }

    lint {
        // Every Lint warning fails the build, as ruff does for Python.
        warningsAsErrors = true
        // Dependabot owns version bumps; these checks would fail CI whenever a release ships.
        disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion")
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
    // Renders @Preview in Android Studio; debug builds only, so it stays out of release.
    debugImplementation(libs.compose.ui.tooling)

    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)

    // Instrumented (integration) tests run on a device with AndroidJUnitRunner, which uses JUnit 4.
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    // Registers the empty activity that compose test rules host content in; debug builds only.
    debugImplementation(libs.compose.ui.test.manifest)
}

kotlin {
    // Build with JDK 21 whatever JDK runs Gradle, so local builds match CI.
    jvmToolchain(21)
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}

ktlint {
    // Pin the ktlint engine itself; the plugin's default changes between plugin releases.
    version = libs.versions.ktlint.get()
}

detekt {
    // detekt's default rules, plus the overrides in config/detekt/detekt.yml.
    buildUponDefaultConfig = true
    config.setFrom(rootProject.file("config/detekt/detekt.yml"))
}

kover {
    reports {
        filters.excludes {
            // UI is covered by screenshot tests, not line coverage.
            annotatedBy("androidx.compose.runtime.Composable")
            classes("*.MainActivity", "*.ComposableSingletons*")
            packages("com.alezenonos.nestbaby.ui.theme")
        }
        verify.rule {
            // Fails koverVerifyDebug when unit tests cover less than this share of non-UI lines.
            minBound(80)
        }
    }
}

// Mutation testing: PIT makes small changes to the code (flips a condition, swaps a return
// value) and reruns the unit tests. A change no test notices is logic the tests run but do not
// check. Kover measures which lines run; this measures whether the tests would catch them being
// wrong. Report: app/build/reports/pitest/debug/index.html
pitest {
    pitestVersion = libs.versions.pitest.get()
    junit5PluginVersion = libs.versions.pitestJunit5.get()
    targetClasses.set(listOf("com.alezenonos.nestbaby.*"))
    // The same UI exclusions as Kover: screenshot tests cover these, not unit tests.
    excludedClasses.set(
        listOf(
            "com.alezenonos.nestbaby.MainActivity*",
            "com.alezenonos.nestbaby.ComposableSingletons*",
            "com.alezenonos.nestbaby.ui.theme.*",
        ),
    )
    // Kotlin's generated null checks: removing one changes no behaviour a test could see.
    avoidCallsTo.set(listOf("kotlin.jvm.internal"))
    // Fails pitestDebug when tests catch under this share of the changes made to lines they run.
    // Lines no test runs are Kover's job, so they do not count here.
    testStrengthThreshold.set(90)
    outputFormats.set(listOf("HTML", "XML"))
    timestampedReports = false
}
