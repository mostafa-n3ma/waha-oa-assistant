# OA session sharing across phone, Mac, and Windows

## Current code paths

- The OA Compose application (Android, iOS, Mac, and the Windows signed-forms desktop app) uses `LoginUseCase` for CAPTCHA login. It stores the OA cookie map and OA username in `DataStoreCookieSessionDataSource` on each device.
- `SessionCookiesStorage` restores those local cookies into Ktor when the process starts. `AppViewModel` checks OA's authenticated home page and opens the login screen when the local cookies are absent or rejected.
- The Windows submit and signed-capture coordinators read that same local cookie map and pass it to their IE Mode tools. Those tools already insert the cookies into the browser before opening OA.
- Car Daily Planner is a separate application. Its Supabase Auth session and generated Supabase configuration are not available to OA assistance, despite the shared repository and database project.

## Database migration

Run `waha_duties_planner/supabase/migrations/202610040001_oa_session_sync.sql` once in the existing Supabase project's SQL Editor. It adds an owner-scoped `oa_session_sync` table without changing the planner tables. Each row holds the current complete OA cookie map for one OA username. Row level security limits reads and writes to the signed-in Supabase user.

The SQL migration is prepared in the repository; it has not been applied to the live project. Never include a Supabase service-role key in any app build.

## Implemented client flow

1. OA assistance now reads the planner project's URL and publishable key at build time. Each OA app installation signs into the **same Supabase account** in the OA login screen; the planner application's private token file is not copied.
2. After a successful OA CAPTCHA login, `LoginUseCase` publishes the full OA cookie map for the OA username when Supabase is connected. A failed upload does not make the local OA login fail.
3. On the OA login screen, “Use session from another device” fetches the selected OA username's cookie map. The app clears old runtime cookies, saves the fetched map locally, and calls OA's session validation endpoint. A rejected shared session leaves the CAPTCHA path available.
4. At startup, the app validates the local OA session. If it fails and the local OA username is known, it tries the cloud copy before showing CAPTCHA.
5. The Windows submit and signed capture coordinators validate the current OA session before starting IE Mode and fetch a cloud replacement when it has expired. The IE Mode tools themselves do not hold Supabase credentials.
6. Ordinary OA sign-out clears the local copy and leaves the cloud copy for other devices. Remote deletion is not yet exposed in the UI.

The OA app must be rebuilt after placing the existing planner project's URL and publishable key in `waha_duties_planner/supabase/planner.local.properties`. Sign into Supabase in OA assistance **before** the first OA CAPTCHA login on the phone so that session is published.

## Validation needed on the actual OA server

- Log in on the phone, import that cookie map on Mac and Windows, and verify the authenticated OA home and a read-only application list.
- Confirm whether a second OA login invalidates the first cookie map and whether OA binds the session to an IP address or browser user agent.
- Test the IE Mode ActiveX submission with the imported cookies and explicit submit confirmation. The database migration alone does not establish that IE Mode will accept a phone-created session.

The OA cookie map grants access to the OA account while the server accepts it. Keep it out of logs and source control. Supabase's project URL and publishable key may be in app configuration; access to cookie rows depends on Supabase Auth and the migration's row level security.
