plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ktlint) apply false
}

tasks.register("ci") {
    group = "verification"
    description = "Runs every check CI runs: ktlint, Android Lint, unit tests and the debug build."
    dependsOn(":app:ktlintCheck", ":app:lintDebug", ":app:testDebugUnitTest", ":app:assembleDebug")
}
