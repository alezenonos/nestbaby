plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ktlint) apply false
    alias(libs.plugins.detekt) apply false
    alias(libs.plugins.kover) apply false
    alias(libs.plugins.pitest) apply false
}

// The checks GitHub runs on every pull request. Mutation testing is left out to save Actions
// minutes: it runs on main and on demand, as part of ci below.
tasks.register("ciQuick") {
    group = "verification"
    description =
        "Runs the pull-request checks: ktlint, detekt, Android Lint, unit tests with coverage, " +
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

tasks.register("ci") {
    group = "verification"
    description = "Runs ciQuick plus mutation testing: what CI runs on main. Run it before every push."
    dependsOn("ciQuick", ":app:pitestDebug")
}
