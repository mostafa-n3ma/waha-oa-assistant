package com.mostafanema.wahaoa.dutiesplanner.shared.data.preferences

import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSUserDomainMask

fun createIosPlannerSavedValuesStore(): PlannerSavedValuesStore {
    val documentsDirectory = NSSearchPathForDirectoriesInDomains(
        directory = NSDocumentDirectory,
        domainMask = NSUserDomainMask,
        expandTilde = true,
    ).first() as String
    return createPlannerSavedValuesStore("$documentsDirectory/$PLANNER_PREFERENCES_FILE_NAME")
}
