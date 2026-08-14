package com.mostafanema.wahaoa.dutiesplanner.shared.data.preferences

import java.io.File

fun createDesktopPlannerSavedValuesStore(): PlannerSavedValuesStore {
    val applicationDirectory = File(System.getProperty("user.home"), ".waha-duties-planner")
    applicationDirectory.mkdirs()
    return createPlannerSavedValuesStore(
        File(applicationDirectory, PLANNER_PREFERENCES_FILE_NAME).absolutePath,
    )
}
