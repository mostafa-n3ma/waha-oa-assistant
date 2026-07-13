package com.mostafanema.wahaoa.domain.model

class SessionExpiredException(
    message: String = "Your OA session expired. Please sign in again.",
) : Exception(message)
