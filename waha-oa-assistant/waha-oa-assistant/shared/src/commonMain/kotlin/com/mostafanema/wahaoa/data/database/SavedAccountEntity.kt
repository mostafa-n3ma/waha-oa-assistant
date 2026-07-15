package com.mostafanema.wahaoa.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "saved_accounts")
internal data class SavedAccountEntity(
    @PrimaryKey val username: String,
    val password: String,
    val lastUsedAt: Long,
    val badgeColor: Int,
)
