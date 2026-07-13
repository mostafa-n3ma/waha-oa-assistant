package com.mostafanema.wahaoa.data.di

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.mostafanema.wahaoa.data.network.SessionCookiesStorage
import com.mostafanema.wahaoa.data.network.createOaHttpClient
import com.mostafanema.wahaoa.data.preferences.DataStoreCookieSessionDataSource
import com.mostafanema.wahaoa.data.repository.AuthRepositoryImpl
import com.mostafanema.wahaoa.domain.datasource.CookieSessionDataSource
import com.mostafanema.wahaoa.domain.repository.AuthRepository
import com.mostafanema.wahaoa.domain.usecase.LoginUseCase
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.cookies.CookiesStorage
import kotlinx.serialization.json.Json
import org.koin.core.module.Module
import org.koin.core.context.startKoin
import org.koin.dsl.module

internal val appModule = module {
    single {
        Json {
            ignoreUnknownKeys = true
            isLenient = true
            encodeDefaults = true
        }
    }
    single<CookieSessionDataSource> {
        DataStoreCookieSessionDataSource(
            dataStore = get<DataStore<Preferences>>(),
            json = get(),
        )
    }
    single<CookiesStorage> { SessionCookiesStorage(get()) }
    single { createOaHttpClient(get<HttpClientEngine>(), get(), get()) }
    single<AuthRepository> { AuthRepositoryImpl(get(), get()) }
    factory { LoginUseCase(get(), get()) }
}

internal fun initKoin(platformModule: Module) {
    startKoin {
        modules(appModule, platformModule)
    }
}
