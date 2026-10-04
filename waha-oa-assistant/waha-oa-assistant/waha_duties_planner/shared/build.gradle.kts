import java.util.Properties
import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

abstract class GeneratePlannerSupabaseConfig : DefaultTask() {
    @get:InputFile
    @get:Optional
    abstract val propertiesFile: RegularFileProperty

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun generate() {
        val input = propertiesFile.asFile.orNull
        val properties = Properties().apply {
            if (input?.exists() == true) input.inputStream().use(::load)
        }
        val url = properties.getProperty("SUPABASE_URL", "").trim()
        val publishableKey = properties.getProperty("SUPABASE_PUBLISHABLE_KEY", "").trim()
        val packageDirectory = outputDirectory.get().asFile.resolve(
            "com/mostafanema/wahaoa/dutiesplanner/shared/data/remote",
        )
        packageDirectory.mkdirs()
        packageDirectory.resolve("PlannerSupabaseBuildConfig.kt").writeText(
            """
            package com.mostafanema.wahaoa.dutiesplanner.shared.data.remote

            internal object PlannerSupabaseBuildConfig {
                const val url: String = ${url.asKotlinStringLiteral()}
                const val publishableKey: String = ${publishableKey.asKotlinStringLiteral()}
            }
            """.trimIndent(),
        )
    }

    private fun String.asKotlinStringLiteral(): String = buildString {
        append('"')
        this@asKotlinStringLiteral.forEach { character ->
            when (character) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                else -> append(character)
            }
        }
        append('"')
    }
}

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.kotlinSerialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

kotlin {
    iosArm64().binaries.framework {
        baseName = "WahaDutiesPlannerShared"
        isStatic = true
    }

    jvm()

    androidTarget {
        compilerOptions {
            jvmTarget = JvmTarget.JVM_11
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.ui)
            implementation(compose.materialIconsExtended)
            implementation(libs.androidx.room.runtime)
            implementation(libs.androidx.sqlite.bundled)
            implementation(libs.androidx.datastore.preferences)
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.datetime)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.supabase.auth)
            implementation(libs.supabase.postgrest)
            implementation(libs.ktor.client.core)
        }
        androidMain.dependencies {
            implementation(libs.ktor.client.okhttp)
        }
        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
        }
        jvmMain.dependencies {
            implementation(libs.ktor.client.cio)
            implementation("org.apache.poi:poi-ooxml:5.5.1")
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }
    }
}

val plannerSupabasePropertiesFile = rootProject.file(
    "waha_duties_planner/supabase/planner.local.properties",
)
val generatedSupabaseConfigDirectory = layout.buildDirectory.dir("generated/supabase/commonMain/kotlin")

val generatePlannerSupabaseConfig by tasks.registering(GeneratePlannerSupabaseConfig::class) {
    propertiesFile.set(plannerSupabasePropertiesFile)
    outputDirectory.set(generatedSupabaseConfigDirectory)
}

kotlin.sourceSets.named("commonMain") {
    kotlin.srcDir(generatedSupabaseConfigDirectory)
}

tasks.configureEach {
    if (name.startsWith("compile", ignoreCase = true) || name.startsWith("ksp", ignoreCase = true)) {
        dependsOn(generatePlannerSupabaseConfig)
    }
}

android {
    namespace = "com.mostafanema.wahaoa.dutiesplanner.shared"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        minSdk = libs.versions.android.minSdk.get().toInt()
    }
}

dependencies {
    add("kspAndroid", libs.androidx.room.compiler)
    add("kspIosArm64", libs.androidx.room.compiler)
    add("kspJvm", libs.androidx.room.compiler)
}

room {
    schemaDirectory("$projectDir/schemas")
}
