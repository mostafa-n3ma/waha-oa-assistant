package com.mostafanema.wahaoa.domain.usecase

import com.mostafanema.wahaoa.domain.model.SavedAccount
import com.mostafanema.wahaoa.domain.repository.SavedAccountRepository
import kotlinx.coroutines.flow.Flow

class ObserveSavedAccountsUseCase(
    private val repository: SavedAccountRepository,
) {
    operator fun invoke(): Flow<List<SavedAccount>> = repository.observeAccounts()
}
