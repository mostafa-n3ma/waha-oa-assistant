package com.mostafanema.wahaoa.dutiesplanner.shared

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaDutiesPlannerDatabase
import com.mostafanema.wahaoa.dutiesplanner.shared.data.PlannerRepository
import com.mostafanema.wahaoa.dutiesplanner.shared.data.preferences.PlannerSavedValuesStore
import com.mostafanema.wahaoa.dutiesplanner.shared.data.remote.PlannerRemoteSynchronizer
import com.mostafanema.wahaoa.dutiesplanner.shared.data.remote.PlannerSupabaseService
import com.mostafanema.wahaoa.dutiesplanner.shared.ui.cars.CarsRoute
import com.mostafanema.wahaoa.dutiesplanner.shared.ui.drivers.DriverCategory
import com.mostafanema.wahaoa.dutiesplanner.shared.ui.drivers.DriverDetailsRoute
import com.mostafanema.wahaoa.dutiesplanner.shared.ui.drivers.DriverSelection
import com.mostafanema.wahaoa.dutiesplanner.shared.ui.drivers.DriversListRoute
import com.mostafanema.wahaoa.dutiesplanner.shared.ui.history.DailyHistoryDetailsRoute
import com.mostafanema.wahaoa.dutiesplanner.shared.ui.history.HistoryRoute
import com.mostafanema.wahaoa.dutiesplanner.shared.ui.planner.DailyPlannerRoute
import com.mostafanema.wahaoa.dutiesplanner.shared.ui.planner.DailyPlannerState
import com.mostafanema.wahaoa.dutiesplanner.shared.ui.planner.PlannerHoliday
import com.mostafanema.wahaoa.dutiesplanner.shared.ui.planner.PlannerDriver
import com.mostafanema.wahaoa.dutiesplanner.shared.ui.planner.PlannerTheme
import com.mostafanema.wahaoa.dutiesplanner.shared.ui.planner.emptyDailyPlannerState
import com.mostafanema.wahaoa.dutiesplanner.shared.ui.preview.PlanImagePreviewRoute
import com.mostafanema.wahaoa.dutiesplanner.shared.ui.settings.HolidaysRoute
import com.mostafanema.wahaoa.dutiesplanner.shared.ui.settings.RefuelHistoryRoute
import com.mostafanema.wahaoa.dutiesplanner.shared.ui.settings.SavedListKind
import com.mostafanema.wahaoa.dutiesplanner.shared.ui.settings.SavedListRoute
import com.mostafanema.wahaoa.dutiesplanner.shared.ui.settings.SettingsRoute
import com.mostafanema.wahaoa.dutiesplanner.shared.domain.toPlannerTimesheetPeriod
import com.mostafanema.wahaoa.dutiesplanner.shared.report.RentDriverWorkbookExporter
import com.mostafanema.wahaoa.dutiesplanner.shared.ui.auth.PlannerConnectionScreen
import com.mostafanema.wahaoa.dutiesplanner.shared.ui.auth.PlannerConnectionState
import io.github.jan.supabase.auth.status.SessionStatus
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

@Composable
fun CarDailyPlannerApp(
    database: WahaDutiesPlannerDatabase,
    savedValuesStore: PlannerSavedValuesStore,
    rentDriverWorkbookExporter: RentDriverWorkbookExporter? = null,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        PlannerTheme(
            darkTheme = true,
            compactTypography = maxWidth < 700.dp,
        ) {
            val dao = remember(database) { database.plannerDao() }
            val remoteService = remember { PlannerSupabaseService.createOrNull() }
            val synchronizer = remember(remoteService, dao, savedValuesStore) {
                remoteService?.let { PlannerRemoteSynchronizer(it, dao, savedValuesStore) }
            }
            val repository = remember(remoteService, synchronizer, dao) {
                if (remoteService != null && synchronizer != null) {
                    PlannerRepository(dao, remoteService, synchronizer)
                } else {
                    null
                }
            }
            var connectionState by remember {
                mutableStateOf<PlannerConnectionState>(
                    if (remoteService == null) {
                        PlannerConnectionState.MissingConfiguration(
                            "Supabase URL or publishable key is missing from planner.local.properties.",
                        )
                    } else {
                        PlannerConnectionState.Initializing
                    },
                )
            }
            val scope = rememberCoroutineScope()

            LaunchedEffect(remoteService, synchronizer) {
                if (remoteService == null || synchronizer == null) return@LaunchedEffect
                remoteService.awaitInitialization()
                remoteService.sessionStatus.collectLatest { status ->
                    when (status) {
                        is SessionStatus.Authenticated -> {
                            connectionState = PlannerConnectionState.Synchronizing
                            connectionState = runCatching {
                                synchronizer.refreshLocalCache()
                                PlannerConnectionState.Ready
                            }.getOrElse { error ->
                                PlannerConnectionState.Error(
                                    error.message ?: "The latest planner data could not be downloaded.",
                                )
                            }
                        }
                        SessionStatus.Initializing -> connectionState = PlannerConnectionState.Initializing
                        is SessionStatus.NotAuthenticated -> connectionState = PlannerConnectionState.SignedOut()
                        is SessionStatus.RefreshFailure -> connectionState = PlannerConnectionState.SignedOut(
                            "Your saved session expired. Please sign in again.",
                        )
                    }
                }
            }

            if (connectionState == PlannerConnectionState.Ready) {
                PlannerContent(
                    database = database,
                    savedValuesStore = savedValuesStore,
                    repository = checkNotNull(repository),
                    rentDriverWorkbookExporter = rentDriverWorkbookExporter,
                )
            } else {
                PlannerConnectionScreen(
                    state = connectionState,
                    onSignIn = { email, password ->
                        val service = remoteService ?: return@PlannerConnectionScreen
                        connectionState = PlannerConnectionState.Initializing
                        scope.launch {
                            runCatching { service.signIn(email, password) }
                                .onFailure { error ->
                                    connectionState = PlannerConnectionState.SignedOut(
                                        error.message ?: "Sign in failed.",
                                    )
                                }
                        }
                    },
                    onRetry = {
                        val activeSynchronizer = synchronizer ?: return@PlannerConnectionScreen
                        connectionState = PlannerConnectionState.Synchronizing
                        scope.launch {
                            connectionState = runCatching {
                                activeSynchronizer.refreshLocalCache()
                                PlannerConnectionState.Ready
                            }.getOrElse { error ->
                                PlannerConnectionState.Error(
                                    error.message ?: "The latest planner data could not be downloaded.",
                                )
                            }
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun PlannerContent(
    database: WahaDutiesPlannerDatabase,
    savedValuesStore: PlannerSavedValuesStore,
    repository: PlannerRepository,
    rentDriverWorkbookExporter: RentDriverWorkbookExporter?,
) {
            val plannerState = remember {
                val tomorrow = Clock.System.now()
                    .toLocalDateTime(TimeZone.currentSystemDefault())
                    .date
                    .plus(1, DateTimeUnit.DAY)
                DailyPlannerState(emptyDailyPlannerState(tomorrow))
            }
            val dao = remember(database) { database.plannerDao() }
            var destination by remember { mutableStateOf<PlannerDestination>(PlannerDestination.DailyPlanner) }
            var detailsBackDestination by remember { mutableStateOf<PlannerDestination>(PlannerDestination.Drivers) }
            var previewBackDestination by remember { mutableStateOf<PlannerDestination>(PlannerDestination.DailyPlanner) }
            LaunchedEffect(dao, plannerState.uiState.planDate) {
                val period = plannerState.uiState.planDate.toPlannerTimesheetPeriod()
                dao.observeHolidays(period.start, period.endInclusive).collect { holidays ->
                    plannerState.updateHolidays(
                        holidays.map { holiday -> PlannerHoliday(holiday.date, holiday.name) },
                    )
                }
            }
            LaunchedEffect(dao) {
                dao.observeWahaCarDirectory().collect(plannerState::updateCars)
            }
            LaunchedEffect(dao) {
                dao.observeRentDrivers().collect(plannerState::updateRentDrivers)
            }
            LaunchedEffect(dao, plannerState.uiState.planDate) {
                val selectedDate = plannerState.uiState.planDate
                val period = selectedDate.toPlannerTimesheetPeriod()
                dao.observeWahaDriverDirectory(period.start, period.endInclusive, selectedDate).collect { drivers ->
                    plannerState.updateDrivers(
                        drivers.map { driver ->
                            PlannerDriver(
                                id = driver.id,
                                wahaId = driver.wahaId,
                                englishName = driver.englishName,
                                arabicName = driver.arabicName,
                                regularDutyDays = driver.regularDutyDays.toInt(),
                                overtimeDays = driver.overtimeDays.toInt(),
                                currentStreakDays = 0,
                                isOnLeave = driver.isOnLeave,
                            )
                        },
                    )
                }
            }
            LaunchedEffect(savedValuesStore) {
                savedValuesStore.values.collect { savedValues ->
                    plannerState.updateSavedValues(
                        users = savedValues.users,
                        destinations = savedValues.destinations,
                    )
                }
            }
            when (val screen = destination) {
                PlannerDestination.DailyPlanner -> DailyPlannerRoute(
                    plannerState = plannerState,
                    repository = repository,
                    onPlanSaved = { date ->
                        previewBackDestination = PlannerDestination.DailyPlanner
                        destination = PlannerDestination.PlanPreview(date)
                    },
                    onOpenHistory = { destination = PlannerDestination.History },
                    onOpenSettings = { destination = PlannerDestination.Settings },
                    onDriverDetails = { driverId, wahaId ->
                        detailsBackDestination = PlannerDestination.DailyPlanner
                        destination = PlannerDestination.DriverDetails(
                            DriverSelection(DriverCategory.WAHA, driverId, wahaId),
                        )
                    },
                )

                PlannerDestination.Drivers -> DriversListRoute(
                    dao = dao,
                    repository = repository,
                    selectedDate = plannerState.uiState.planDate,
                    rentDriverWorkbookExporter = rentDriverWorkbookExporter,
                    onBack = { destination = PlannerDestination.Settings },
                    onDriverSelected = { selection ->
                        detailsBackDestination = PlannerDestination.Drivers
                        destination = PlannerDestination.DriverDetails(selection)
                    },
                )

                PlannerDestination.Cars -> CarsRoute(
                    dao = dao,
                    repository = repository,
                    defaultRefillDate = plannerState.uiState.planDate,
                    onBack = { destination = PlannerDestination.Settings },
                )

                PlannerDestination.Settings -> SettingsRoute(
                    dao = dao,
                    repository = repository,
                    defaultDate = plannerState.uiState.planDate,
                    onBack = { destination = PlannerDestination.DailyPlanner },
                    onOpenDrivers = { destination = PlannerDestination.Drivers },
                    onOpenCars = { destination = PlannerDestination.Cars },
                    onOpenRefills = { destination = PlannerDestination.Refuels },
                    onOpenUsers = { destination = PlannerDestination.SavedUsers },
                    onOpenDestinations = { destination = PlannerDestination.SavedDestinations },
                    onOpenHolidays = { destination = PlannerDestination.Holidays },
                )

                PlannerDestination.History -> HistoryRoute(
                    dao = dao,
                    repository = repository,
                    onBack = { destination = PlannerDestination.DailyPlanner },
                    onOpenDate = { date -> destination = PlannerDestination.HistoryDetails(date) },
                )

                is PlannerDestination.HistoryDetails -> DailyHistoryDetailsRoute(
                    dao = dao,
                    repository = repository,
                    date = screen.date,
                    onBack = { destination = PlannerDestination.History },
                    onDeleted = { destination = PlannerDestination.History },
                    onDateChanged = { newDate -> destination = PlannerDestination.HistoryDetails(newDate) },
                    onPreview = {
                        previewBackDestination = screen
                        destination = PlannerDestination.PlanPreview(screen.date)
                    },
                )

                is PlannerDestination.PlanPreview -> PlanImagePreviewRoute(
                    dao = dao,
                    date = screen.date,
                    onBack = { destination = previewBackDestination },
                )

                PlannerDestination.Refuels -> RefuelHistoryRoute(
                    dao = dao,
                    repository = repository,
                    defaultDate = plannerState.uiState.planDate,
                    onBack = { destination = PlannerDestination.Settings },
                )

                PlannerDestination.SavedUsers -> SavedListRoute(
                    store = savedValuesStore,
                    repository = repository,
                    kind = SavedListKind.USERS,
                    onBack = { destination = PlannerDestination.Settings },
                )

                PlannerDestination.SavedDestinations -> SavedListRoute(
                    store = savedValuesStore,
                    repository = repository,
                    kind = SavedListKind.DESTINATIONS,
                    onBack = { destination = PlannerDestination.Settings },
                )

                PlannerDestination.Holidays -> HolidaysRoute(
                    dao = dao,
                    repository = repository,
                    defaultDate = plannerState.uiState.planDate,
                    onBack = { destination = PlannerDestination.Settings },
                )

                is PlannerDestination.DriverDetails -> DriverDetailsRoute(
                    dao = dao,
                    repository = repository,
                    selection = screen.selection,
                    selectedDate = plannerState.uiState.planDate,
                    onBack = { destination = detailsBackDestination },
                )
            }
}

private sealed interface PlannerDestination {
    data object DailyPlanner : PlannerDestination
    data object History : PlannerDestination
    data object Settings : PlannerDestination
    data object Drivers : PlannerDestination
    data object Cars : PlannerDestination
    data object Refuels : PlannerDestination
    data object SavedUsers : PlannerDestination
    data object SavedDestinations : PlannerDestination
    data object Holidays : PlannerDestination
    data class HistoryDetails(val date: kotlinx.datetime.LocalDate) : PlannerDestination
    data class PlanPreview(val date: kotlinx.datetime.LocalDate) : PlannerDestination
    data class DriverDetails(val selection: DriverSelection) : PlannerDestination
}
