package com.mostafanema.wahaoa.dutiesplanner.shared

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaDutiesPlannerDatabase
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.seedPlannerDemoDataIfEmpty
import com.mostafanema.wahaoa.dutiesplanner.shared.data.preferences.PlannerSavedValuesStore
import com.mostafanema.wahaoa.dutiesplanner.shared.ui.cars.CarsRoute
import com.mostafanema.wahaoa.dutiesplanner.shared.ui.drivers.DriverCategory
import com.mostafanema.wahaoa.dutiesplanner.shared.ui.drivers.DriverDetailsRoute
import com.mostafanema.wahaoa.dutiesplanner.shared.ui.drivers.DriverSelection
import com.mostafanema.wahaoa.dutiesplanner.shared.ui.drivers.DriversListRoute
import com.mostafanema.wahaoa.dutiesplanner.shared.ui.planner.DailyPlannerRoute
import com.mostafanema.wahaoa.dutiesplanner.shared.ui.planner.DailyPlannerState
import com.mostafanema.wahaoa.dutiesplanner.shared.ui.planner.PlannerHoliday
import com.mostafanema.wahaoa.dutiesplanner.shared.ui.planner.PlannerDriver
import com.mostafanema.wahaoa.dutiesplanner.shared.ui.planner.PlannerTheme
import com.mostafanema.wahaoa.dutiesplanner.shared.ui.planner.sampleDailyPlannerState
import com.mostafanema.wahaoa.dutiesplanner.shared.domain.toPlannerTimesheetPeriod

@Composable
fun CarDailyPlannerApp(
    database: WahaDutiesPlannerDatabase,
    savedValuesStore: PlannerSavedValuesStore,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        PlannerTheme(
            darkTheme = true,
            compactTypography = maxWidth < 700.dp,
        ) {
            val plannerState = remember { DailyPlannerState(sampleDailyPlannerState()) }
            val dao = remember(database) { database.plannerDao() }
            var destination by remember { mutableStateOf<PlannerDestination>(PlannerDestination.DailyPlanner) }
            var detailsBackDestination by remember { mutableStateOf<PlannerDestination>(PlannerDestination.Drivers) }
            LaunchedEffect(dao) {
                dao.seedPlannerDemoDataIfEmpty()
            }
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
                    plannerState.mergeSavedValues(
                        users = savedValues.users,
                        destinations = savedValues.destinations,
                    )
                }
            }
            when (val screen = destination) {
                PlannerDestination.DailyPlanner -> DailyPlannerRoute(
                    plannerState = plannerState,
                    savedValuesStore = savedValuesStore,
                    onOpenDrivers = { destination = PlannerDestination.Drivers },
                    onOpenCars = { destination = PlannerDestination.Cars },
                    onDriverDetails = { driverId, wahaId ->
                        detailsBackDestination = PlannerDestination.DailyPlanner
                        destination = PlannerDestination.DriverDetails(
                            DriverSelection(DriverCategory.WAHA, driverId, wahaId),
                        )
                    },
                )

                PlannerDestination.Drivers -> DriversListRoute(
                    dao = dao,
                    selectedDate = plannerState.uiState.planDate,
                    onBack = { destination = PlannerDestination.DailyPlanner },
                    onDriverSelected = { selection ->
                        detailsBackDestination = PlannerDestination.Drivers
                        destination = PlannerDestination.DriverDetails(selection)
                    },
                )

                PlannerDestination.Cars -> CarsRoute(
                    dao = dao,
                    defaultRefillDate = plannerState.uiState.planDate,
                    onBack = { destination = PlannerDestination.DailyPlanner },
                )

                is PlannerDestination.DriverDetails -> DriverDetailsRoute(
                    dao = dao,
                    selection = screen.selection,
                    selectedDate = plannerState.uiState.planDate,
                    onBack = { destination = detailsBackDestination },
                )
            }
        }
    }
}

private sealed interface PlannerDestination {
    data object DailyPlanner : PlannerDestination
    data object Drivers : PlannerDestination
    data object Cars : PlannerDestination
    data class DriverDetails(val selection: DriverSelection) : PlannerDestination
}
