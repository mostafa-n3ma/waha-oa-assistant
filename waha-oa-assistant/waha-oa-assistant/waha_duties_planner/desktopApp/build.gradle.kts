import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

dependencies {
    implementation(project(":waha_duties_planner:shared"))
    implementation(compose.desktop.currentOs)
    implementation(libs.kotlinx.coroutinesSwing)
}

sourceSets {
    main {
        resources.srcDir(rootProject.file("shared/src/commonMain/composeResources/drawable"))
    }
}

compose.desktop {
    application {
        mainClass = "com.mostafanema.wahaoa.dutiesplanner.MainKt"
        nativeDistributions {
            modules("jdk.unsupported", "java.desktop", "java.logging", "java.naming", "java.xml")
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = "CarDailyPlanner"
            packageVersion = "1.0.3"
            linux {
                iconFile.set(project.file("src/main/resources/car_daily_planner_icon.png"))
            }
            macOS {
                iconFile.set(project.file("src/main/resources/car_daily_planner_icon.icns"))
            }
            windows {
                iconFile.set(project.file("src/main/resources/car_daily_planner_icon.ico"))
            }
        }
    }
}
