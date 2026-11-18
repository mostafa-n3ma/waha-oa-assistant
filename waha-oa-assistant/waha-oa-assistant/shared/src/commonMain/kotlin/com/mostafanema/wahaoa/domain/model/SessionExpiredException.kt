package com.mostafanema.wahaoa.domain.model

class SessionExpiredException(
    message: String = "Your OA session expired. Please sign in again.",
) : Exception(message)

/** Access denied is not proof that the OA login session expired. */
class BalanceAccessDeniedException : Exception("OA denied the balance request (HTTP 403). The balance update stopped; your login was kept.")
