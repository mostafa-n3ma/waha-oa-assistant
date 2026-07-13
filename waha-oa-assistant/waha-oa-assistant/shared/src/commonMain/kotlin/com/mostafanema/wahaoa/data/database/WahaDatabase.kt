package com.mostafanema.wahaoa.data.database

import androidx.room.ConstructedBy
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.Dispatchers

internal const val DATABASE_FILE_NAME = "waha_oa.db"

@Database(
    entities = [ApplicationEntity::class, ApplicationActivityPeriodEntity::class],
    version = 1,
    exportSchema = true,
)
@ConstructedBy(WahaDatabaseConstructor::class)
internal abstract class WahaDatabase : RoomDatabase() {
    abstract fun applicationDao(): ApplicationDao
}

@Suppress("NO_ACTUAL_FOR_EXPECT")
internal expect object WahaDatabaseConstructor : RoomDatabaseConstructor<WahaDatabase> {
    override fun initialize(): WahaDatabase
}

internal fun buildWahaDatabase(
    builder: RoomDatabase.Builder<WahaDatabase>,
): WahaDatabase = builder
    .setDriver(BundledSQLiteDriver())
    .setQueryCoroutineContext(Dispatchers.Default)
    .build()
