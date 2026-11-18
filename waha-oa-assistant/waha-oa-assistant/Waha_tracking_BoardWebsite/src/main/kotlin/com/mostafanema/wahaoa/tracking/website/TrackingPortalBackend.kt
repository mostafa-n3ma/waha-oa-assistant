package com.mostafanema.wahaoa.tracking.website

import com.mostafanema.wahaoa.domain.model.Employee
import com.mostafanema.wahaoa.domain.model.OaApplication

/** Server-side boundary. Implementations must resolve the employee from a verified session. */
interface TrackingPortalBackend {
    suspend fun employeeForVerifiedSession(sessionToken: String): Employee?
    suspend fun applicationsForVerifiedSession(sessionToken: String): List<OaApplication>
}

// Phone lookup, Firebase token verification, and employee-scoped Supabase access
// will be wired here. Never accept a browser-supplied employee ID as authorization.
