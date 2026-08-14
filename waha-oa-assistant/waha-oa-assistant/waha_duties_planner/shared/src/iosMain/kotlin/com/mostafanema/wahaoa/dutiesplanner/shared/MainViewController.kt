package com.mostafanema.wahaoa.dutiesplanner.shared

import androidx.compose.ui.window.ComposeUIViewController
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.PLANNER_DATABASE_FILE_NAME
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.createWahaDutiesPlannerDatabase
import com.mostafanema.wahaoa.dutiesplanner.shared.data.preferences.createIosPlannerSavedValuesStore
import platform.Foundation.NSHomeDirectory
import platform.UIKit.UIViewController

fun MainViewController(): UIViewController {
    val savedValuesStore = createIosPlannerSavedValuesStore()
    val database = createWahaDutiesPlannerDatabase("${NSHomeDirectory()}/Documents/$PLANNER_DATABASE_FILE_NAME")
    return ComposeUIViewController {
        CarDailyPlannerApp(database = database, savedValuesStore = savedValuesStore)
    }
}
