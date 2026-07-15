package com.mostafanema.wahaoa.domain.repository

import com.mostafanema.wahaoa.domain.model.SavedAccount
import kotlinx.coroutines.flow.Flow

interface SavedAccountRepository {
    fun observeAccounts(): Flow<List<SavedAccount>>

    suspend fun saveAccount(account: SavedAccount)
}
