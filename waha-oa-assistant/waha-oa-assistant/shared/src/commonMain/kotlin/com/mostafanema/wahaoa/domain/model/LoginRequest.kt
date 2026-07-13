package com.mostafanema.wahaoa.domain.model

data class LoginRequest(
    val username: String,
    val password: String,
    val verificationCode: String,
)
