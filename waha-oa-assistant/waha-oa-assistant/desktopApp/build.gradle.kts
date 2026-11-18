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
    implementation(libs.filekit.core)

    implementation(libs.compose.uiToolingPreview)
    implementation(libs.compose.components.resources)
}

val oaDesktopVersion = providers.gradleProperty("oaDesktopVersion").orElse("1.0.2")

compose.desktop {
    application {
        mainClass = "com.mostafanema.wahaoa.MainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = "com.mostafanema.wahaoa"
            packageVersion = oaDesktopVersion.get()
            modules("jdk.unsupported")
            macOS {
                iconFile.set(project.file("src/main/resources/WahaOAAssistance.icns"))
                fileAssociation("application/pdf", "pdf", "PDF document")
            }
            windows {
                iconFile.set(project.file("src/main/resources/waha_oa_icon.ico"))
                fileAssociation("application/pdf", "pdf", "PDF document")
            }
            linux {
                iconFile.set(project.file("src/main/resources/waha_oa_icon.png"))
                fileAssociation("application/pdf", "pdf", "PDF document")
            }
        }
    }
}
