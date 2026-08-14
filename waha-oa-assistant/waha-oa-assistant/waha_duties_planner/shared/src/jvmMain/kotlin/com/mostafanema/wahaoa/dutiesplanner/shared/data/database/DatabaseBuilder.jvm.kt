package com.mostafanema.wahaoa.dutiesplanner.shared.data.database

import androidx.room.Room

fun createWahaDutiesPlannerDatabase(path: String): WahaDutiesPlannerDatabase =
    buildWahaDutiesPlannerDatabase(
        Room.databaseBuilder<WahaDutiesPlannerDatabase>(
            name = path,
            factory = WahaDutiesPlannerDatabaseConstructor::initialize,
        ),
    )
