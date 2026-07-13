package com.mostafanema.wahaoa.data.di

import com.mostafanema.wahaoa.data.database.DATABASE_FILE_NAME
import com.mostafanema.wahaoa.data.database.createDatabaseBuilder
import com.mostafanema.wahaoa.data.preferences.PREFERENCES_FILE_NAME
import com.mostafanema.wahaoa.data.preferences.createPreferencesDataStore
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.darwin.Darwin
import org.koin.dsl.module
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSUserDomainMask

@OptIn(ExperimentalForeignApi::class)
private fun documentsDirectory(): String = requireNotNull(
    NSFileManager.defaultManager.URLForDirectory(
        directory = NSDocumentDirectory,
        inDomain = NSUserDomainMask,
        appropriateForURL = null,
        create = true,
        error = null,
    )?.path,
)

private val iosPlatformModule = module {
    single { createPreferencesDataStore("${documentsDirectory()}/$PREFERENCES_FILE_NAME") }
    single { createDatabaseBuilder("${documentsDirectory()}/$DATABASE_FILE_NAME") }
    single<HttpClientEngine> { Darwin.create() }
}

internal fun initKoinIos() {
    initKoin(iosPlatformModule)
}
