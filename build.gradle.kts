plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ktlint) apply false
    alias(libs.plugins.detekt) apply false
    alias(libs.plugins.kover) apply false
}

tasks.register("ci") {
    group = "verification"
    description =
        "Runs every check CI runs: ktlint, detekt, Android Lint, unit tests with coverage, " +
        "screenshot tests and the debug build."
    dependsOn(
        ":app:ktlintCheck",
        ":app:detektMain",
        ":app:detektTest",
        ":app:lintDebug",
        ":app:testDebugUnitTest",
        ":app:koverVerifyDebug",
        ":app:testDebugScreenshotTestDefaultTestSuite",
        ":app:assembleDebug",
    )
}
