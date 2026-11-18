# Waha Tracking Board Website

The employee portal now uses manual administrator approval. Firebase phone/SMS authentication is not used; Firebase remains the static hosting provider.

## Current-period applications

The employee board shows only applications whose activity dates overlap the current 26th–25th timesheet period, using Baghdad time. Swap work/rest ranges are included. Creation date is used only when activity dates are unavailable; records without any dates are excluded. Apply `202610120001_tracking_current_period.sql` to filter inside Supabase before returning data. The browser applies the same filter as a fallback until that migration is installed.

## Language and time

All three screens have an English/Arabic selector, saved across pages in browser storage. Arabic uses RTL layout; phone numbers and reference codes stay LTR. Displayed request, expiry and sync times use 12-hour AM/PM format. Employee names and OA workflow text remain as supplied by OA.

## Employee flow

1. Select a name and request access.
2. A four-digit reference appears. Tap WhatsApp to send a prepared message to +9647825313141.
3. The administrator verifies the person, matches the reference and employee, and approves.
4. The waiting page checks every five seconds and opens that employee's applications when approved.

Each browser generates a random 256-bit secret. Only its SHA-256 hash is stored in Supabase. The short reference is not a login credential. Pending references are unique and expire after ten minutes. Approved browser sessions last 90 days; refreshing/reopening the same site resumes the session. Rejection, expiry, revocation, and sign-out deny future reads. Sign-out requires approval again. Clearing browser storage or switching browser/device also requires approval. Existing cached data already seen cannot be remotely erased.

The public dropdown exposes only employee ID/name. Phone numbers and other employee details remain administrator-only. Secrets are sent in HTTPS POST bodies, never URLs. Each application read resolves the employee from the approved browser secret and restricts cache rows to that employee AND the approving admin's Supabase owner ID. No browser-supplied employee/owner ID authorizes reads. Cache rows without an employee ID will not appear; refresh and sync the cache with correct employee mapping.

## Supabase setup

Run migrations in order:

- `202610100001_oa_application_cache.sql` (existing application cache)
- `202610100002_oa_tracking_employees.sql` (existing directory: 42 JSON employees and blank phones)
- `202610100003_tracking_access_approval.sql` (new requests and access functions)

Authorize your existing email/password admin user using its UUID from Authentication > Users:

```sql
insert into public.oa_tracking_admins(user_id)
values ('YOUR_AUTH_USER_UUID') on conflict do nothing;
```

Use the same Supabase account that uploads OA applications. Anonymous users cannot read requests, employee contact details, browser-secret hashes, or the application cache directly. Only approved admins can approve/reject requests; admins can revoke their own approved sessions. The anonymous request endpoint caps pending requests at 500. This is not comprehensive bot protection; a production deployment with abuse needs edge/IP throttling or CAPTCHA. Never auto-approve requests based on matching references alone.

## Local website

From the Gradle root:

```sh
./gradlew :Waha_tracking_BoardWebsite:run
```

Open http://127.0.0.1:8080 for the employee portal, `/admin/requests` for the approval queue, and `/admin/employees` for the phone editor. The dashboard orders pending requests first, refreshes every ten seconds, and shows employee, reference, request time, expiry and actions. Admin sessions are persisted in browser storage, shared across the two admin pages, and refreshed before access-token expiry. Passwords are not stored. Sign out clears the saved session.

The JVM module depends on `:shared` and preserves the existing apps' employee JSON and shared models. Access rules execute in Supabase database functions. The JVM server is needed only for local static-page development, not for the deployed approval flow.

Configuration: `SUPABASE_URL`, `SUPABASE_PUBLISHABLE_KEY`, optional `WAHA_TRACKING_HOST`/`WAHA_TRACKING_PORT`. Local development falls back to the planner's existing local properties. Never use a service-role key in public configuration.

## Firebase Hosting

Project: `waha-tracking-board`. From the Gradle root:

```sh
./gradlew :Waha_tracking_BoardWebsite:exportFirebaseHosting
```

This exports static pages and public Supabase configuration into `build/firebaseHosting`. From this module directory, deploy using `firebase deploy --only hosting --project waha-tracking-board` after logging into Firebase CLI. Deployment is not automatic. Hosting must use HTTPS; Supabase handles approval and scoped data reads without an always-running personal device. The Firebase configuration file remains available for future use, but employee sign-in makes no Firebase Auth calls and sends no automated messages.

## Verification

Build: `./gradlew :Waha_tracking_BoardWebsite:build`. JavaScript: `node --check src/main/resources/web/portal.js` and `requests.js`.

Database security regression test uses embedded PostgreSQL PGlite 0.5.8 installed separately for development:

```sh
NODE_PATH=/path/to/pglite/node_modules node tests/approval-access.cjs
```

It applies all three migrations to an isolated database and verifies pending denial, approval, rejection, expiry, revocation, sign-out, secret/reference separation, direct-table permissions, and employee/owner isolation. This does not alter a live Supabase project.

## Employee balances

The assistance app action **Update balances** runs `UpdateAllEmployeesBalencesUseCase` manually. It checks annual leave and overtime sequentially with a 60-second delay between calls and a visible countdown, uploads successful snapshots to Supabase, and saves them locally in account-scoped DataStore entries. Failed checks/uploads are reported individually and retain previous values. An expired OA session or HTTP 403 stops the batch with a dashboard error, without automatically clearing the login or navigating away. Application-refresh session expiry is consumed before navigation so the dashboard does not repeat it after signing in. Only a fully successful batch advances the persisted “Last complete balance cache” date. No balance checks run during launch/application refresh or draft creation. Successful employee/type checkpoints and the next allowed request time persist in preferences scoped to the Supabase and OA accounts. Update balances resumes unfinished work; Pause preserves progress; Start new balance update explicitly starts over. The app restores progress after restart. Previously uploaded partial values from the earlier version are imported as checkpoints. A fully complete batch automatically makes the next update a fresh batch.

Apply `202610120004_tracking_saved_balances.sql` after `202610120002_tracking_balances.sql`. The HTTP repair migration is not required for this saved-only implementation. The new migration permits owner-scoped authenticated uploads, adds the approved-employee-only `tracking_my_balances` RPC, and replaces the old balance RPC with a cached read. Neither website RPC contacts OA or reads OA session cookies.

The website displays leave remaining days, overtime remaining 90-day/year allowances, and separate timestamps in header tags. Missing balances explicitly show “Not synced yet”. It continues to display the last successful data when OA is unavailable. Deploy updated resources after exporting Firebase Hosting.

Tests: `tests/balances.cjs` verifies database access isolation and cached-only reads (legacy HTTP is mocked); `tests/saved-balances-ui.cjs` verifies the four cards, header tags and absence of live check buttons. Shared use-case tests cover delays, partial failures, upload failures, expired sessions and cancellation.
