package com.mostafanema.wahaoa.data.database

import androidx.room.Room
import androidx.room.RoomDatabase

internal fun createDatabaseBuilder(path: String): RoomDatabase.Builder<WahaDatabase> =
    Room.databaseBuilder<WahaDatabase>(
        name = path,
        factory = WahaDatabaseConstructor::initialize,
    )
