package com.mostafanema.wahaoa.dutiesplanner.shared.data.preferences

import android.content.Context

fun createPlannerSavedValuesStore(context: Context): PlannerSavedValuesStore =
    createPlannerSavedValuesStore(
        context.filesDir.resolve(PLANNER_PREFERENCES_FILE_NAME).absolutePath,
    )
