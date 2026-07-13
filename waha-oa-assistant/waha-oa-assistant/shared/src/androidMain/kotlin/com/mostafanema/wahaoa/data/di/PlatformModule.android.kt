package com.mostafanema.wahaoa.data.di

import android.content.Context
import com.mostafanema.wahaoa.data.database.createDatabaseBuilder
import com.mostafanema.wahaoa.data.preferences.PREFERENCES_FILE_NAME
import com.mostafanema.wahaoa.data.preferences.createPreferencesDataStore
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import org.koin.dsl.module

private fun androidPlatformModule(context: Context) = module {
    single { createPreferencesDataStore(context.filesDir.resolve(PREFERENCES_FILE_NAME).absolutePath) }
    single { createDatabaseBuilder(context) }
    single<HttpClientEngine> { OkHttp.create() }
}

fun initKoinAndroid(context: Context) {
    initKoin(androidPlatformModule(context))
}
