import java.util.Properties

abstract class GenerateTrackingPublicConfig : DefaultTask() {
    @get:InputFile @get:Optional
    abstract val configFile: RegularFileProperty
    @get:Input abstract val environmentUrl: Property<String>
    @get:Input abstract val environmentKey: Property<String>
    @get:OutputDirectory abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun generate() {
        val config = Properties().apply { configFile.orNull?.asFile?.inputStream()?.use { load(it) } }
        val url = environmentUrl.get().ifBlank { config.getProperty("SUPABASE_URL", "") }
        val key = environmentKey.get().ifBlank { config.getProperty("SUPABASE_PUBLISHABLE_KEY", "") }
        require(url.startsWith("https://") && key.isNotBlank()) { "Configure the Supabase project URL and publishable key before exporting Hosting." }
        val directory = outputDirectory.get().asFile.resolve("api").apply { mkdirs() }
        directory.resolve("public-config").writeText("supabase-url=$url\nsupabase-key=$key")
    }
}

plugins {
    alias(libs.plugins.kotlinJvm)
    application
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(projects.shared)
}

application {
    mainClass.set("com.mostafanema.wahaoa.tracking.website.MainKt")
}

// Shared brings overlapping AndroidX/JetBrains desktop runtime artifacts.
distributions {
    main {
        contents {
            duplicatesStrategy = DuplicatesStrategy.EXCLUDE
        }
    }
}

val hostingDirectory = layout.buildDirectory.dir("firebaseHosting")
val generateTrackingPublicConfig by tasks.registering(GenerateTrackingPublicConfig::class) {
    val localConfig = rootProject.file("waha_duties_planner/supabase/planner.local.properties")
    if (localConfig.isFile) configFile.set(localConfig)
    environmentUrl.set(providers.environmentVariable("SUPABASE_URL").orElse(""))
    environmentKey.set(providers.environmentVariable("SUPABASE_PUBLISHABLE_KEY").orElse(""))
    outputDirectory.set(layout.buildDirectory.dir("generated/trackingPublicConfig"))
}
val exportFirebaseHosting by tasks.registering(Sync::class) {
    group = "distribution"
    description = "Prepare the website's static files for Firebase Hosting."
    from("src/main/resources/web")
    from(generateTrackingPublicConfig.flatMap { it.outputDirectory })
    into(hostingDirectory)
}
