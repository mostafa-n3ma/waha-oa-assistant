package com.mostafanema.wahaoa.data.database

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

internal data class ApplicationWithPeriods(
    @Embedded val application: ApplicationEntity,
    @Relation(
        parentColumn = "runId",
        entityColumn = "runId",
    )
    val periods: List<ApplicationActivityPeriodEntity>,
)

@Dao
internal interface ApplicationDao {
    @Transaction
    @Query("SELECT * FROM applications ORDER BY completedTime DESC, runId DESC")
    fun observeAll(): Flow<List<ApplicationWithPeriods>>

    @Query("SELECT runId FROM applications WHERE sourceAccountUsername = :accountUsername")
    suspend fun getRunIds(accountUsername: String): List<String>

    @Query(
        "UPDATE applications SET sourceAccountUsername = :accountUsername " +
            "WHERE sourceAccountUsername IS NULL",
    )
    suspend fun assignUnownedApplications(accountUsername: String): Int

    @Query("DELETE FROM applications WHERE runId = processKeyId")
    suspend fun removeMalformedLegacyRows(): Int

    @Query("SELECT * FROM applications WHERE employeeName IS NULL AND rawDetails IS NOT NULL")
    suspend fun getApplicationsMissingEmployeeNames(): List<ApplicationEntity>

    @Query("UPDATE applications SET employeeName = :employeeName WHERE runId = :runId")
    suspend fun updateEmployeeName(runId: String, employeeName: String)

    @Query(
        """
        UPDATE applications
        SET detailsState = 'METADATA_ONLY'
        WHERE type = 'URGENT_WORK'
          AND detailsState = 'COMPLETE'
          AND NOT EXISTS (
              SELECT 1 FROM application_activity_periods periods
              WHERE periods.runId = applications.runId
          )
        """,
    )
    suspend fun resetUrgentDetailsMissingPeriods(): Int

    @Transaction
    @Query(
        "SELECT * FROM applications WHERE (detailsState != 'COMPLETE' " +
            "OR (type = 'SWAP' AND bucket != 'HAVE_DONE')) " +
            "AND sourceAccountUsername = :accountUsername",
    )
    suspend fun getIncomplete(accountUsername: String): List<ApplicationWithPeriods>

    @Query("SELECT * FROM applications WHERE runId IN (:runIds)")
    suspend fun getApplications(runIds: List<String>): List<ApplicationEntity>

    @Upsert
    suspend fun upsertApplications(applications: List<ApplicationEntity>)

    @Upsert
    suspend fun upsertApplication(application: ApplicationEntity)

    @Query("DELETE FROM application_activity_periods WHERE runId = :runId")
    suspend fun deletePeriods(runId: String)

    @Upsert
    suspend fun upsertPeriods(periods: List<ApplicationActivityPeriodEntity>)

    @Query("UPDATE applications SET detailsState = 'FAILED' WHERE runId = :runId")
    suspend fun markDetailsFailed(runId: String)

    @Query("DELETE FROM applications WHERE runId = :runId")
    suspend fun delete(runId: String)

    @Query(
        "DELETE FROM applications WHERE sourceAccountUsername = :accountUsername " +
            "AND runId NOT IN (:remoteRunIds)",
    )
    suspend fun deleteMissing(accountUsername: String, remoteRunIds: Set<String>): Int

    @Query("DELETE FROM applications WHERE sourceAccountUsername = :accountUsername")
    suspend fun deleteForAccount(accountUsername: String): Int

    @Query("DELETE FROM applications")
    suspend fun deleteAll(): Int

    @Transaction
    suspend fun replaceDetails(
        application: ApplicationEntity,
        periods: List<ApplicationActivityPeriodEntity>,
    ) {
        upsertApplication(application)
        deletePeriods(application.runId)
        if (periods.isNotEmpty()) upsertPeriods(periods)
    }
}
