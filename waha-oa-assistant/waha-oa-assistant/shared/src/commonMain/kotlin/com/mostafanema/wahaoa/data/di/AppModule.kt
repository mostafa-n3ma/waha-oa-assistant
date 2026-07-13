package com.mostafanema.wahaoa.data.di

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.mostafanema.wahaoa.data.database.RoomApplicationLocalDataSource
import com.mostafanema.wahaoa.data.database.WahaDatabase
import com.mostafanema.wahaoa.data.database.buildWahaDatabase
import com.mostafanema.wahaoa.data.network.OaApplicationRemoteDataSource
import com.mostafanema.wahaoa.data.network.SessionCookiesStorage
import com.mostafanema.wahaoa.data.network.createOaHttpClient
import com.mostafanema.wahaoa.data.preferences.DataStoreCookieSessionDataSource
import com.mostafanema.wahaoa.data.repository.ApplicationRepositoryImpl
import com.mostafanema.wahaoa.data.repository.AuthRepositoryImpl
import com.mostafanema.wahaoa.data.repository.AnnualLeaveRepositoryImpl
import com.mostafanema.wahaoa.data.repository.EmployeeRepositoryImpl
import com.mostafanema.wahaoa.domain.datasource.ApplicationLocalDataSource
import com.mostafanema.wahaoa.domain.datasource.ApplicationRemoteDataSource
import com.mostafanema.wahaoa.domain.datasource.CookieSessionDataSource
import com.mostafanema.wahaoa.domain.repository.ApplicationRepository
import com.mostafanema.wahaoa.domain.repository.AuthRepository
import com.mostafanema.wahaoa.domain.repository.AnnualLeaveRepository
import com.mostafanema.wahaoa.domain.repository.EmployeeRepository
import com.mostafanema.wahaoa.domain.usecase.CreateAnnualLeaveDraftUseCase
import com.mostafanema.wahaoa.domain.usecase.GetAnnualLeaveBalanceUseCase
import com.mostafanema.wahaoa.domain.usecase.GetEmployeesUseCase
import com.mostafanema.wahaoa.domain.usecase.LoginUseCase
import com.mostafanema.wahaoa.domain.usecase.ObserveDashboardUseCase
import com.mostafanema.wahaoa.domain.usecase.ObserveApplicationsUseCase
import com.mostafanema.wahaoa.domain.usecase.SyncApplicationsUseCase
import com.mostafanema.wahaoa.domain.usecase.SaveAnnualLeaveDraftUseCase
import com.mostafanema.wahaoa.presentation.AppViewModel
import com.mostafanema.wahaoa.presentation.home.HomeViewModel
import com.mostafanema.wahaoa.presentation.applications.ApplicationsViewModel
import com.mostafanema.wahaoa.presentation.login.LoginViewModel
import com.mostafanema.wahaoa.presentation.annualleave.AnnualLeaveViewModel
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.cookies.CookiesStorage
import kotlinx.serialization.json.Json
import org.koin.core.module.Module
import org.koin.core.context.startKoin
import org.koin.core.module.dsl.viewModelOf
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
    single<WahaDatabase> { buildWahaDatabase(get()) }
    single { get<WahaDatabase>().applicationDao() }
    single<ApplicationLocalDataSource> { RoomApplicationLocalDataSource(get()) }
    single<ApplicationRemoteDataSource> { OaApplicationRemoteDataSource(get(), get()) }
    single<AuthRepository> { AuthRepositoryImpl(get(), get()) }
    single<ApplicationRepository> { ApplicationRepositoryImpl(get(), get()) }
    single<EmployeeRepository> { EmployeeRepositoryImpl(get()) }
    single<AnnualLeaveRepository> { AnnualLeaveRepositoryImpl(get(), get()) }
    factory { LoginUseCase(get(), get()) }
    factory { ObserveDashboardUseCase(get()) }
    factory { ObserveApplicationsUseCase(get()) }
    factory { SyncApplicationsUseCase(get()) }
    factory { GetEmployeesUseCase(get()) }
    factory { CreateAnnualLeaveDraftUseCase(get()) }
    factory { GetAnnualLeaveBalanceUseCase(get()) }
    factory { SaveAnnualLeaveDraftUseCase(get()) }
    viewModelOf(::AppViewModel)
    viewModelOf(::LoginViewModel)
    viewModelOf(::HomeViewModel)
    viewModelOf(::ApplicationsViewModel)
    viewModelOf(::AnnualLeaveViewModel)
}

internal fun initKoin(platformModule: Module) {
    startKoin {
        modules(appModule, platformModule)
    }
}
