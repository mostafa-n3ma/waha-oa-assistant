package com.mostafanema.wahaoa.dutiesplanner.shared.data.database

import android.content.Context
import androidx.room.Room

fun createWahaDutiesPlannerDatabase(context: Context): WahaDutiesPlannerDatabase =
    buildWahaDutiesPlannerDatabase(
        Room.databaseBuilder<WahaDutiesPlannerDatabase>(
            context = context.applicationContext,
            name = context.getDatabasePath(PLANNER_DATABASE_FILE_NAME).absolutePath,
            factory = WahaDutiesPlannerDatabaseConstructor::initialize,
        ),
    )
