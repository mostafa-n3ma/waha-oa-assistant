package com.mostafanema.wahaoa.data.repository

import com.mostafanema.wahaoa.data.database.SavedAccountDao
import com.mostafanema.wahaoa.data.database.SavedAccountEntity
import com.mostafanema.wahaoa.domain.model.SavedAccount
import com.mostafanema.wahaoa.domain.repository.SavedAccountRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.random.Random

internal class SavedAccountRepositoryImpl(
    private val dao: SavedAccountDao,
) : SavedAccountRepository {
    override fun observeAccounts(): Flow<List<SavedAccount>> =
        dao.observeAccounts().map { accounts -> accounts.map(SavedAccountEntity::toDomain) }

    override suspend fun saveAccount(account: SavedAccount) {
        val existing = dao.getAccounts()
        val current = existing.firstOrNull { it.username.equals(account.username, ignoreCase = true) }
        val badgeColor = current?.badgeColor ?: unusedBadgeColor(existing.mapTo(mutableSetOf()) { it.badgeColor })
        dao.upsert(account.copy(badgeColor = badgeColor).toEntity())
    }
}

private fun SavedAccountEntity.toDomain() = SavedAccount(
    username = username,
    password = password,
    lastUsedAt = lastUsedAt,
    badgeColor = badgeColor,
)

private fun SavedAccount.toEntity() = SavedAccountEntity(
    username = username,
    password = password,
    lastUsedAt = lastUsedAt,
    badgeColor = badgeColor,
)

private fun unusedBadgeColor(used: Set<Int>): Int {
    ACCOUNT_BADGE_COLORS.filterNot(used::contains).randomOrNull()?.let { return it }
    while (true) {
        val red = Random.nextInt(55, 190)
        val green = Random.nextInt(55, 190)
        val blue = Random.nextInt(55, 190)
        val candidate = (0xFF shl 24) or (red shl 16) or (green shl 8) or blue
        if (candidate !in used) return candidate
    }
}

private val ACCOUNT_BADGE_COLORS = listOf(
    0xFF1565C0.toInt(),
    0xFFC62828.toInt(),
    0xFF2E7D32.toInt(),
    0xFF6A1B9A.toInt(),
    0xFFEF6C00.toInt(),
    0xFF00838F.toInt(),
    0xFF4E342E.toInt(),
    0xFF37474F.toInt(),
)
