import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

dependencies {
    implementation(projects.shared)
    implementation(compose.desktop.currentOs)
    implementation(libs.kotlinx.coroutinesSwing)
    implementation(libs.compose.components.resources)
    implementation(libs.filekit.core)
    implementation(libs.koin.core)
    implementation(libs.kotlinx.datetime)
}

compose.desktop {
    application {
        mainClass = "com.mostafanema.wahaoa.signedforms.MainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Msi)
            packageName = "WahaSignedForms"
            packageVersion = "1.0.0"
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
