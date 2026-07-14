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

    @Query("SELECT runId FROM applications")
    suspend fun getRunIds(): List<String>

    @Query("DELETE FROM applications WHERE runId = processKeyId")
    suspend fun removeMalformedLegacyRows(): Int

    @Query("SELECT * FROM applications WHERE employeeName IS NULL AND rawDetails IS NOT NULL")
    suspend fun getApplicationsMissingEmployeeNames(): List<ApplicationEntity>

    @Query("UPDATE applications SET employeeName = :employeeName WHERE runId = :runId")
    suspend fun updateEmployeeName(runId: String, employeeName: String)

    @Transaction
    @Query("SELECT * FROM applications WHERE detailsState != 'COMPLETE'")
    suspend fun getIncomplete(): List<ApplicationWithPeriods>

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

    @Query("DELETE FROM applications WHERE runId NOT IN (:remoteRunIds)")
    suspend fun deleteMissing(remoteRunIds: Set<String>): Int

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
