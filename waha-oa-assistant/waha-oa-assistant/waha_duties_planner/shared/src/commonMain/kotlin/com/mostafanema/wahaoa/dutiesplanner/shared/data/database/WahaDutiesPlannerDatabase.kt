package com.mostafanema.wahaoa.dutiesplanner.shared.data.database

import androidx.room.ConstructedBy
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlinx.coroutines.Dispatchers

const val PLANNER_DATABASE_FILE_NAME = "waha_duties_planner.db"

@Database(
    entities = [
        WahaDriverEntity::class,
        RentDriverEntity::class,
        WahaCarEntity::class,
        CarFuelRefillEntity::class,
        WahaDriverLeaveEntity::class,
        PlannerHolidayEntity::class,
        WahaAssignmentHistoryEntity::class,
        RentAssignmentHistoryEntity::class,
    ],
    version = 3,
    exportSchema = true,
)
@TypeConverters(PlannerTypeConverters::class)
@ConstructedBy(WahaDutiesPlannerDatabaseConstructor::class)
abstract class WahaDutiesPlannerDatabase : RoomDatabase() {
    abstract fun plannerDao(): PlannerDao
}

@Suppress("NO_ACTUAL_FOR_EXPECT")
expect object WahaDutiesPlannerDatabaseConstructor :
    RoomDatabaseConstructor<WahaDutiesPlannerDatabase> {
    override fun initialize(): WahaDutiesPlannerDatabase
}

fun buildWahaDutiesPlannerDatabase(
    builder: RoomDatabase.Builder<WahaDutiesPlannerDatabase>,
): WahaDutiesPlannerDatabase = builder
    .setDriver(BundledSQLiteDriver())
    .setQueryCoroutineContext(Dispatchers.Default)
    .addMigrations(PlannerMigration1To2, PlannerMigration2To3)
    .build()

private val PlannerMigration1To2 = object : Migration(1, 2) {
    override fun migrate(connection: androidx.sqlite.SQLiteConnection) {
        connection.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `planner_holidays` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `date` TEXT NOT NULL,
                `name` TEXT NOT NULL
            )
            """.trimIndent(),
        )
        connection.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_planner_holidays_date` ON `planner_holidays` (`date`)",
        )
    }
}

private val PlannerMigration2To3 = object : Migration(2, 3) {
    override fun migrate(connection: androidx.sqlite.SQLiteConnection) {
        connection.execSQL("DROP INDEX IF EXISTS `index_waha_assignment_history_carId_date`")
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_waha_assignment_history_carId_date` " +
                "ON `waha_assignment_history` (`carId`, `date`)",
        )
    }
}
