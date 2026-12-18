plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ktlint) apply false
    alias(libs.plugins.detekt) apply false
}

tasks.register("ci") {
    group = "verification"
    description = "Runs every check CI runs: ktlint, detekt, Android Lint, unit tests and the debug build."
    dependsOn(":app:ktlintCheck", ":app:detektMain", ":app:detektTest", ":app:lintDebug", ":app:testDebugUnitTest", ":app:assembleDebug")
}
