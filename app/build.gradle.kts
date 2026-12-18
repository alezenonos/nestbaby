plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ktlint)
    alias(libs.plugins.detekt)
    alias(libs.plugins.kover)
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
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    testOptions {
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
