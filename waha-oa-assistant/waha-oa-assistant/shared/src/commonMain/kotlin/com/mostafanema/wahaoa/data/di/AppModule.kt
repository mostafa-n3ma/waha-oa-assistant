package com.mostafanema.wahaoa.data.di

import com.mostafanema.wahaoa.data.repository.SwapRepositoryImpl
import com.mostafanema.wahaoa.domain.repository.SwapRepository
import com.mostafanema.wahaoa.domain.usecase.CreateSwapDraftUseCase
import com.mostafanema.wahaoa.domain.usecase.SaveSwapDraftUseCase
import com.mostafanema.wahaoa.presentation.swap.SwapViewModel
import com.mostafanema.wahaoa.domain.datasource.ApplicationCacheRemoteDataSource
import com.mostafanema.wahaoa.domain.usecase.SyncCachedApplicationsUseCase
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.mostafanema.wahaoa.data.database.RoomApplicationLocalDataSource
import com.mostafanema.wahaoa.data.database.WahaDatabase
import com.mostafanema.wahaoa.data.database.buildWahaDatabase
import com.mostafanema.wahaoa.data.network.OaApplicationRemoteDataSource
import com.mostafanema.wahaoa.data.network.SessionCookiesStorage
import com.mostafanema.wahaoa.data.network.createOaHttpClient
import com.mostafanema.wahaoa.data.preferences.DataStoreCookieSessionDataSource
import com.mostafanema.wahaoa.data.remote.OaSessionSyncService
import com.mostafanema.wahaoa.data.remote.GatewayDeviceService
import com.mostafanema.wahaoa.data.network.GatewayOaHealthProbe
import com.mostafanema.wahaoa.data.repository.ApplicationRepositoryImpl
import com.mostafanema.wahaoa.data.repository.AuthRepositoryImpl
import com.mostafanema.wahaoa.data.repository.BiometricEmployeeRepositoryImpl
import com.mostafanema.wahaoa.data.repository.AnnualLeaveRepositoryImpl
import com.mostafanema.wahaoa.data.repository.EmployeeRepositoryImpl
import com.mostafanema.wahaoa.data.repository.OvertimeRepositoryImpl
import com.mostafanema.wahaoa.data.repository.SavedAccountRepositoryImpl
import com.mostafanema.wahaoa.data.repository.UrgentWorkRepositoryImpl
import com.mostafanema.wahaoa.domain.datasource.ApplicationLocalDataSource
import com.mostafanema.wahaoa.domain.datasource.ApplicationRemoteDataSource
import com.mostafanema.wahaoa.domain.datasource.CookieSessionDataSource
import com.mostafanema.wahaoa.domain.datasource.RuntimeCookieStore
import com.mostafanema.wahaoa.domain.repository.ApplicationRepository
import com.mostafanema.wahaoa.domain.repository.AuthRepository
import com.mostafanema.wahaoa.domain.repository.BiometricEmployeeRepository
import com.mostafanema.wahaoa.domain.repository.AnnualLeaveRepository
import com.mostafanema.wahaoa.domain.repository.EmployeeRepository
import com.mostafanema.wahaoa.domain.repository.OvertimeRepository
import com.mostafanema.wahaoa.domain.repository.SavedAccountRepository
import com.mostafanema.wahaoa.domain.repository.UrgentWorkRepository
import com.mostafanema.wahaoa.domain.usecase.CreateAnnualLeaveDraftUseCase
import com.mostafanema.wahaoa.domain.usecase.GetAnnualLeaveBalanceUseCase
import com.mostafanema.wahaoa.domain.usecase.GetEmployeesUseCase
import com.mostafanema.wahaoa.domain.usecase.GenerateTimesheetEventsCsvUseCase
import com.mostafanema.wahaoa.domain.usecase.LoginUseCase
import com.mostafanema.wahaoa.domain.usecase.RestoreSharedOaSessionUseCase
import com.mostafanema.wahaoa.domain.usecase.ObserveDashboardUseCase
import com.mostafanema.wahaoa.domain.usecase.ObserveApplicationsUseCase
import com.mostafanema.wahaoa.domain.usecase.ObserveSavedAccountsUseCase
import com.mostafanema.wahaoa.domain.usecase.SyncApplicationsUseCase
import com.mostafanema.wahaoa.domain.usecase.SaveAnnualLeaveDraftUseCase
import com.mostafanema.wahaoa.domain.usecase.CreateOvertimeDraftUseCase
import com.mostafanema.wahaoa.domain.usecase.GetOvertimeCountersUseCase
import com.mostafanema.wahaoa.domain.usecase.SaveOvertimeDraftUseCase
import com.mostafanema.wahaoa.domain.usecase.CreateUrgentWorkDraftUseCase
import com.mostafanema.wahaoa.domain.usecase.DeleteApplicationDraftUseCase
import com.mostafanema.wahaoa.presentation.AppViewModel
import com.mostafanema.wahaoa.presentation.home.HomeViewModel
import com.mostafanema.wahaoa.presentation.eventexport.EventExportViewModel
import com.mostafanema.wahaoa.presentation.applications.ApplicationsViewModel
import com.mostafanema.wahaoa.presentation.login.LoginViewModel
import com.mostafanema.wahaoa.presentation.annualleave.AnnualLeaveViewModel
import com.mostafanema.wahaoa.presentation.overtime.OvertimeViewModel
import com.mostafanema.wahaoa.presentation.overtimeability.OvertimeAbilityViewModel
import com.mostafanema.wahaoa.presentation.urgentwork.UrgentWorkViewModel
import com.mostafanema.wahaoa.presentation.submissionrequests.SubmissionRequestsViewModel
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
    single { OaSessionSyncService() }
    single { GatewayDeviceService(get()) }
    single { GatewayOaHealthProbe(get(), get(), get()) }
    single<ApplicationCacheRemoteDataSource> { get<OaSessionSyncService>() }
    factory { SyncCachedApplicationsUseCase(get(), get()) }
    single<com.mostafanema.wahaoa.domain.repository.EmployeeBalanceCacheRepository> {
        com.mostafanema.wahaoa.data.preferences.DataStoreEmployeeBalanceCacheRepository(get(), get(), get(), get())
    }
    factory { com.mostafanema.wahaoa.domain.usecase.UpdateAllEmployeesBalencesUseCase(get(), get(), get(), get()) }
    single { SessionCookiesStorage(get()) }
    single<CookiesStorage> { get<SessionCookiesStorage>() }
    single<RuntimeCookieStore> { get<SessionCookiesStorage>() }
    single { createOaHttpClient(get<HttpClientEngine>(), get(), get()) }
    single<WahaDatabase> { buildWahaDatabase(get()) }
    single { get<WahaDatabase>().applicationDao() }
    single { get<WahaDatabase>().savedAccountDao() }
    single<ApplicationLocalDataSource> { RoomApplicationLocalDataSource(get()) }
    single<ApplicationRemoteDataSource> { OaApplicationRemoteDataSource(get(), get()) }
    single<AuthRepository> { AuthRepositoryImpl(get(), get()) }
    single<BiometricEmployeeRepository> { BiometricEmployeeRepositoryImpl(get()) }
    single<ApplicationRepository> { ApplicationRepositoryImpl(get(), get(), get()) }
    single<EmployeeRepository> { EmployeeRepositoryImpl(get()) }
    single<AnnualLeaveRepository> { AnnualLeaveRepositoryImpl(get(), get()) }
    single<OvertimeRepository> { OvertimeRepositoryImpl(get(), get()) }
    single<SwapRepository> { SwapRepositoryImpl(get(), get()) }
    factory { CreateSwapDraftUseCase(get()) }
    factory { SaveSwapDraftUseCase(get()) }
    viewModelOf(::SwapViewModel)
    single<UrgentWorkRepository> { UrgentWorkRepositoryImpl(get(), get()) }
    single<SavedAccountRepository> { SavedAccountRepositoryImpl(get()) }
    factory { LoginUseCase(get(), get(), get(), get(), get()) }
    factory { RestoreSharedOaSessionUseCase(get(), get(), get(), get()) }
    factory { ObserveSavedAccountsUseCase(get()) }
    factory { ObserveDashboardUseCase(get()) }
    factory { ObserveApplicationsUseCase(get()) }
    factory { SyncApplicationsUseCase(get()) }
    factory { GetEmployeesUseCase(get()) }
    factory { GenerateTimesheetEventsCsvUseCase(get()) }
    factory { CreateAnnualLeaveDraftUseCase(get()) }
    factory { GetAnnualLeaveBalanceUseCase(get()) }
    factory { SaveAnnualLeaveDraftUseCase(get()) }
    factory { CreateOvertimeDraftUseCase(get()) }
    factory { GetOvertimeCountersUseCase(get()) }
    factory { SaveOvertimeDraftUseCase(get()) }
    factory { CreateUrgentWorkDraftUseCase(get()) }
    factory { DeleteApplicationDraftUseCase(get()) }
    viewModelOf(::AppViewModel)
    viewModelOf(::LoginViewModel)
    viewModelOf(::HomeViewModel)
    viewModelOf(::EventExportViewModel)
    viewModelOf(::ApplicationsViewModel)
    viewModelOf(::AnnualLeaveViewModel)
    viewModelOf(::OvertimeViewModel)
    viewModelOf(::OvertimeAbilityViewModel)
    viewModelOf(::UrgentWorkViewModel)
    viewModelOf(::SubmissionRequestsViewModel)
}

internal fun initKoin(platformModule: Module) {
    startKoin {
        modules(appModule, platformModule)
    }
}
