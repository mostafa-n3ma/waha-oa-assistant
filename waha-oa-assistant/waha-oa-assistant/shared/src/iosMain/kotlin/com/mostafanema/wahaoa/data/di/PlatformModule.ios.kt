package com.mostafanema.wahaoa.data.di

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
private val iosPlatformModule = module {
    single {
        val documentDirectory = requireNotNull(
            NSFileManager.defaultManager.URLForDirectory(
                directory = NSDocumentDirectory,
                inDomain = NSUserDomainMask,
                appropriateForURL = null,
                create = true,
                error = null,
            )?.path,
        )
        createPreferencesDataStore("$documentDirectory/$PREFERENCES_FILE_NAME")
    }
    single<HttpClientEngine> { Darwin.create() }
}

internal fun initKoinIos() {
    initKoin(iosPlatformModule)
}
