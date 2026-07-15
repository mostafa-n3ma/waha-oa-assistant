package com.mostafanema.wahaoa.domain.model

data class SavedAccount(
    val username: String,
    val password: String,
    val lastUsedAt: Long,
    val badgeColor: Int = 0,
)
