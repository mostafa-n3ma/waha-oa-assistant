import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    kotlin("jvm") version "2.3.10"
    id("org.jetbrains.compose") version "1.11.1"
    id("org.jetbrains.kotlin.plugin.compose") version "2.3.10"
}

group = "com.mostafanema.wahatimesheet"
version = "1.5.4"

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.11.0")
    implementation("org.apache.poi:poi-ooxml:5.5.1")
    implementation("org.xerial:sqlite-jdbc:3.51.2.0")

    testImplementation(kotlin("test-junit5"))
}

compose.desktop {
    application {
        mainClass = "com.mostafanema.wahatimesheet.MainKt"
        nativeDistributions {
            modules("java.sql")
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = "WahaTimesheetAssistance"
            packageVersion = "1.5.4"
            description = "Local timesheet and attendance workflow assistant"
            vendor = "Mostafa Nema"
            macOS {
                iconFile.set(project.file("src/main/resources/WahaTimesheet.icns"))
            }
        }
    }
}

tasks.test {
    useJUnitPlatform()
}
