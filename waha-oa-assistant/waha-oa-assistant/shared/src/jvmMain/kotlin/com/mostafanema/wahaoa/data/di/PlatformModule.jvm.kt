package com.mostafanema.wahaoa.data.di

import com.mostafanema.wahaoa.data.database.DATABASE_FILE_NAME
import com.mostafanema.wahaoa.data.database.createDatabaseBuilder
import com.mostafanema.wahaoa.data.preferences.PREFERENCES_FILE_NAME
import com.mostafanema.wahaoa.data.preferences.createPreferencesDataStore
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.cio.CIO
import org.koin.dsl.module
import java.io.File

private val desktopPlatformModule = module {
    single {
        val appDirectory = appDirectory()
        createDatabaseBuilder(File(appDirectory, DATABASE_FILE_NAME).absolutePath)
    }
    single {
        val appDirectory = appDirectory()
        createPreferencesDataStore(File(appDirectory, PREFERENCES_FILE_NAME).absolutePath)
    }
    single<HttpClientEngine> { CIO.create() }
}

private fun appDirectory(): File =
    File(System.getProperty("user.home"), ".waha-oa-assistant").apply(File::mkdirs)

fun initKoinDesktop() {
    initKoin(desktopPlatformModule)
}
