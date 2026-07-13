package com.mostafanema.wahaoa.data.database

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase

internal fun createDatabaseBuilder(context: Context): RoomDatabase.Builder<WahaDatabase> =
    Room.databaseBuilder<WahaDatabase>(
        context = context.applicationContext,
        name = context.getDatabasePath(DATABASE_FILE_NAME).absolutePath,
        factory = WahaDatabaseConstructor::initialize,
    )
