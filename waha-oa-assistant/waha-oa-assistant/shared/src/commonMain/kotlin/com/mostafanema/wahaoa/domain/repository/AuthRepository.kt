package com.mostafanema.wahaoa.domain.repository

import com.mostafanema.wahaoa.domain.model.CaptchaImage
import com.mostafanema.wahaoa.domain.model.CookieSession
import com.mostafanema.wahaoa.domain.model.LoginRequest

interface AuthRepository {
    suspend fun getCaptcha(): Result<CaptchaImage>

    suspend fun login(request: LoginRequest): Result<CookieSession>

    suspend fun isSessionValid(): Boolean
}
