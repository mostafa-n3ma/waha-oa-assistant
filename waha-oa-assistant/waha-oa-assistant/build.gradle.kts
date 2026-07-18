plugins {
    // this is necessary to avoid the plugins to be loaded multiple times
    // in each subproject's classloader
    alias(libs.plugins.androidApplication) apply false
    alias(libs.plugins.androidLibrary) apply false
    alias(libs.plugins.composeMultiplatform) apply false
    alias(libs.plugins.composeCompiler) apply false
    alias(libs.plugins.kotlinAndroid) apply false
    alias(libs.plugins.kotlinJvm) apply false
    alias(libs.plugins.kotlinMultiplatform) apply false
    alias(libs.plugins.kotlinSerialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.room) apply false
}

// Windows/OneDrive can lock KSP and Room generated files mid-build. CI and local
// builds may opt into a non-synced output root without changing source locations.
providers.environmentVariable("WAHA_BUILD_ROOT").orNull?.let { externalRoot ->
    subprojects {
        layout.buildDirectory.set(file("$externalRoot/${project.name}"))
    }
}
