package com.mostafanema.wahaoa.data.database

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "applications")
internal data class ApplicationEntity(
    @PrimaryKey val runId: String,
    val processKeyId: String,
    val flowId: String,
    val processId: String,
    val flowProcess: String,
    val type: String,
    val bucket: String,
    val workName: String,
    val flowStatus: String?,
    val sponsor: String?,
    val sourceAccountUsername: String?,
    val sponsorDepartment: String?,
    val workStep: String?,
    val currentStep: String?,
    val currentUser: String?,
    val completedTime: String?,
    val operation: String?,
    val employeeId: String?,
    val employeeName: String?,
    val applicationDate: String?,
    val detailsState: String,
    val rawMetadata: String?,
    val rawDetails: String?,
)

@Entity(
    tableName = "application_activity_periods",
    primaryKeys = ["runId", "position"],
    foreignKeys = [
        ForeignKey(
            entity = ApplicationEntity::class,
            parentColumns = ["runId"],
            childColumns = ["runId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("runId")],
)
internal data class ApplicationActivityPeriodEntity(
    val runId: String,
    val position: Int,
    val startDate: String,
    val endDateInclusive: String,
)
