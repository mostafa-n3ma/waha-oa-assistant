package com.mostafanema.wahaoa.data.database

import androidx.room.ConstructedBy
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor
import androidx.room.migration.Migration
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import kotlinx.coroutines.Dispatchers

internal const val DATABASE_FILE_NAME = "waha_oa.db"

@Database(
    entities = [
        ApplicationEntity::class,
        ApplicationActivityPeriodEntity::class,
        SavedAccountEntity::class,
    ],
    version = 3,
    exportSchema = true,
)
@ConstructedBy(WahaDatabaseConstructor::class)
internal abstract class WahaDatabase : RoomDatabase() {
    abstract fun applicationDao(): ApplicationDao
    abstract fun savedAccountDao(): SavedAccountDao
}

@Suppress("NO_ACTUAL_FOR_EXPECT")
internal expect object WahaDatabaseConstructor : RoomDatabaseConstructor<WahaDatabase> {
    override fun initialize(): WahaDatabase
}

internal fun buildWahaDatabase(
    builder: RoomDatabase.Builder<WahaDatabase>,
): WahaDatabase = builder
    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
    .setDriver(BundledSQLiteDriver())
    .setQueryCoroutineContext(Dispatchers.Default)
    .build()

internal val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            """
            CREATE TABLE IF NOT EXISTS saved_accounts (
                username TEXT NOT NULL,
                password TEXT NOT NULL,
                lastUsedAt INTEGER NOT NULL,
                badgeColor INTEGER NOT NULL,
                PRIMARY KEY(username)
            )
            """.trimIndent(),
        )
        connection.execSQL("ALTER TABLE applications ADD COLUMN sourceAccountUsername TEXT")
    }
}

internal val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE applications ADD COLUMN currentStep TEXT")
        connection.execSQL("ALTER TABLE applications ADD COLUMN currentUser TEXT")
    }
}
