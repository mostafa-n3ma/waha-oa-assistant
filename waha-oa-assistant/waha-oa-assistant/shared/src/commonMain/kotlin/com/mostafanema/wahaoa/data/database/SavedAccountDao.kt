package com.mostafanema.wahaoa.data.database

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
internal interface SavedAccountDao {
    @Query("SELECT * FROM saved_accounts ORDER BY lastUsedAt DESC, username ASC")
    fun observeAccounts(): Flow<List<SavedAccountEntity>>

    @Query("SELECT * FROM saved_accounts")
    suspend fun getAccounts(): List<SavedAccountEntity>

    @Upsert
    suspend fun upsert(account: SavedAccountEntity)
}
