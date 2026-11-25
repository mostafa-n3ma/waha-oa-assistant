import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

dependencies {
    implementation(projects.shared)
    implementation(compose.desktop.currentOs)
    implementation(libs.compose.material3)
    implementation(compose.materialIconsExtended)
    implementation(libs.androidx.lifecycle.viewmodelCompose)
    implementation(libs.androidx.lifecycle.runtimeCompose)
    implementation(libs.kotlinx.coroutinesSwing)
    implementation(libs.compose.components.resources)
    implementation(libs.filekit.core)
    implementation(libs.koin.core)
    implementation(libs.koin.compose)
    implementation(libs.koin.compose.viewmodel)
    implementation(libs.kotlinx.datetime)
    implementation(libs.ktor.client.core)
}

val signedFormsVersion = providers.gradleProperty("signedFormsVersion").orElse("1.0.1")

compose.desktop {
    application {
        mainClass = "com.mostafanema.wahaoa.signedforms.MainKt"
        jvmArgs += "-Dwaha.app.version=${signedFormsVersion.get()}"
        nativeDistributions {
            targetFormats(TargetFormat.Msi)
            packageName = "WahaSignedForms"
            packageVersion = signedFormsVersion.get()
            windows.iconFile.set(project.file("src/main/resources/waha_app_icon.ico"))
            modules("jdk.unsupported")
            appResourcesRootDir.set(
                rootProject.layout.projectDirectory.dir(
                    "tools/windows-signed-capture-agent/package-resources",
                ),
            )
        }
    }
}
