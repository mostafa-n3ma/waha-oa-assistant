package com.mostafanema.wahaoa.dutiesplanner

import androidx.compose.ui.res.painterResource
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import com.mostafanema.wahaoa.dutiesplanner.shared.CarDailyPlannerApp
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.PLANNER_DATABASE_FILE_NAME
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.createWahaDutiesPlannerDatabase
import com.mostafanema.wahaoa.dutiesplanner.shared.data.preferences.createDesktopPlannerSavedValuesStore
import com.mostafanema.wahaoa.dutiesplanner.shared.report.DesktopRentDriverWorkbookExporter
import java.io.File

fun main() {
    val savedValuesStore = createDesktopPlannerSavedValuesStore()
    val databaseDirectory = File(System.getProperty("user.home"), ".waha-duties-planner").apply { mkdirs() }
    val database = createWahaDutiesPlannerDatabase(File(databaseDirectory, PLANNER_DATABASE_FILE_NAME).absolutePath)
    application {
        Window(
            onCloseRequest = ::exitApplication,
            title = "Car Daily Planner",
            icon = painterResource("car_daily_planner_icon.png"),
        ) {
            CarDailyPlannerApp(
                database = database,
                savedValuesStore = savedValuesStore,
                rentDriverWorkbookExporter = DesktopRentDriverWorkbookExporter(),
            )
        }
    }
}
