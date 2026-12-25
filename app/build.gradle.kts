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
        // The release workflow sets these from the version tag and its run number (Play needs a
        // larger versionCode for every upload); other builds keep the defaults.
        versionCode = setting("nestbaby.versionCode", "NESTBABY_VERSION_CODE").ifEmpty { "1" }.toInt()
        versionName = setting("nestbaby.versionName", "NESTBABY_VERSION_NAME").ifEmpty { "0.1.0" }

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // The end-to-end sync tests talk to the real backend and need test accounts, so the
        // ordinary integration run leaves them out; CI runs them in their own job.
        testInstrumentationRunnerArguments["notPackage"] = "com.alezenonos.nestbaby.sync.e2e,com.alezenonos.nestbaby.update"

        // Where the backend and the sync service are. Not secrets (every installed app carries
        // them), but kept out of the repository: set them as Gradle properties (for example in
        // ~/.gradle/gradle.properties) or environment variables. Empty means "not configured".
        buildConfigField("String", "SUPABASE_URL", quoted(setting("nestbaby.supabaseUrl", "NESTBABY_SUPABASE_URL")))
        buildConfigField(
            "String",
            "SUPABASE_PUBLISHABLE_KEY",
            quoted(setting("nestbaby.supabasePublishableKey", "NESTBABY_SUPABASE_PUBLISHABLE_KEY")),
        )
        buildConfigField("String", "POWERSYNC_URL", quoted(setting("nestbaby.powersyncUrl", "NESTBABY_POWERSYNC_URL")))
        // The reports service's public project key. Empty: no crash reports or usage summaries at all.
        buildConfigField("String", "REPORTS_KEY", quoted(setting("nestbaby.reportsKey", "NESTBABY_REPORTS_KEY")))
        // The web client ID of the project in Google Cloud, not a secret. Empty: no "Continue with Google".
        buildConfigField(
            "String",
            "GOOGLE_WEB_CLIENT_ID",
            quoted(setting("nestbaby.googleWebClientId", "NESTBABY_GOOGLE_WEB_CLIENT_ID")),
        )
    }

    // The upload key signs release bundles for Google Play, which re-signs them with the app's
    // own key (Play App Signing). Only the release workflow has it, from its secrets; without it
    // a release build is left unsigned, and the workflow refuses an unsigned bundle.
    val uploadKeystore = setting("nestbaby.uploadKeystore", "NESTBABY_UPLOAD_KEYSTORE")
    if (uploadKeystore.isNotEmpty()) {
        signingConfigs.create("upload") {
            storeFile = file(uploadKeystore)
            storePassword = setting("nestbaby.uploadKeystorePassword", "NESTBABY_UPLOAD_KEYSTORE_PASSWORD")
            keyAlias = setting("nestbaby.uploadKeyAlias", "NESTBABY_UPLOAD_KEY_ALIAS")
            keyPassword = setting("nestbaby.uploadKeyPassword", "NESTBABY_UPLOAD_KEY_PASSWORD")
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("upload")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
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
    // Which way up a picture was taken, on Android 8, whose own decoder does not turn it.
    implementation(libs.androidx.exifinterface)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    // Renders @Preview in Android Studio; debug builds only, so it stays out of release.
    debugImplementation(libs.compose.ui.tooling)

    // Local-first sync: the on-device database, sign-in and uploads to the backend.
    implementation(libs.powersync.core)
    implementation(libs.powersync.connector.supabase)
    implementation(libs.supabase.auth)
    implementation(libs.supabase.postgrest)
    implementation(libs.supabase.storage)

    // "Continue with Google": the phone's own account sheet, which needs Play services before Android 14.
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services)
    implementation(libs.googleid)

    testImplementation(libs.junit.jupiter)
    testImplementation(libs.kotlinx.coroutines.test)
    testRuntimeOnly(libs.junit.platform.launcher)

    // Instrumented (integration) tests run on a device with AndroidJUnitRunner, which uses JUnit 4.
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.kotlinx.coroutines.test)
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
            classes("*.MainActivity", "*.NestBabyApplication", "*.ComposableSingletons*", "*.BuildConfig")
            packages("com.alezenonos.nestbaby.ui.theme")
            // Thin adapters over the backend and sync libraries; the end-to-end sync test on an
            // emulator covers them, against the real services.
            packages("com.alezenonos.nestbaby.sync.backend")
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
            "com.alezenonos.nestbaby.NestBabyApplication*",
            "com.alezenonos.nestbaby.ComposableSingletons*",
            "com.alezenonos.nestbaby.ui.theme.*",
            "com.alezenonos.nestbaby.BuildConfig",
            "com.alezenonos.nestbaby.sync.backend.*",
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

/** A Gradle property, else an environment variable, else empty. */
fun setting(
    property: String,
    environmentVariable: String,
): String =
    providers
        .gradleProperty(property)
        .orElse(providers.environmentVariable(environmentVariable))
        .getOrElse("")

/** [value] as a Java string literal for a BuildConfig field. */
fun quoted(value: String): String = "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
