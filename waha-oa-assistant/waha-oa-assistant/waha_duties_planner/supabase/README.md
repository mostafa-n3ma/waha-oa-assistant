# Supabase setup for Car Daily Planner

Supabase/PostgreSQL is the remote source of truth for the planner. Room will remain
an on-device cache so screens can keep observing local `Flow` queries.

## Values required by the apps

Create a Supabase project and copy these values from **Project Settings > API** (or
the project's **Connect** dialog):

- Project URL, for example `https://example.supabase.co`
- Publishable key, beginning with `sb_publishable_`

The publishable key is designed for client applications when Row Level Security is
enabled. Never put the database password, secret key, or `service_role` key in the
Android, iOS, or desktop app.

## Create the database

For the initial setup, open **SQL Editor** in the Supabase dashboard and run:

`migrations/202608150001_initial_planner_schema.sql`

Then run:

`migrations/202608150002_atomic_daily_plan.sql`

To import the existing Google Sheet data, run these two migrations in order:

1. `migrations/202608150003_legacy_import_support.sql`
2. `migrations/202608150004_import_google_sheet_data.sql`

For persisted Waha car ordering, also run:

`migrations/202608160001_waha_car_display_order.sql`

For persisted Waha and rent driver ordering, also run:

`migrations/202608160002_driver_display_order.sql`

To let a saved daily plan be moved to another date atomically, also run:

`migrations/202608160003_move_daily_plan_date.sql`

To repair rent rows missing from saved daily plans and verify both Waha and rent
insert counts, also run:

`migrations/202609160001_repair_rent_daily_plan.sql`

For editing or removing annual leave from driver details, also run:

`migrations/202610270001_edit_driver_leave.sql`

This adds the atomic leave replacement function required by the updated app.
Consecutive registered leave days appear as one period, including across timesheet boundaries.

The data import replaces any temporary/test planner records already in Supabase.
It imports the source history exactly where possible and marks incomplete or
conflicting old rows as legacy, without weakening validation for new plans.

The migration creates the planner tables, relationships, enum values, validation
triggers, timestamps, grants, authenticated-only Row Level Security policies, the
atomic daily-plan replacement function used by Save, and the real legacy records.

## Authentication

Create the planner administrator through Supabase Authentication. The initial RLS
policy allows authenticated users and denies anonymous clients. Before adding other
employees, replace the initial policy with role-based planner membership policies.

## Planned application integration

1. Configure the URL and publishable key per platform without committing them. (Implemented)
2. Sign in through Supabase Auth. (Implemented)
3. Fetch remote data at launch and replace/update the Room cache. (Implemented)
4. Send edits to Supabase first, then refresh the affected Room records. (Implemented)
5. Add an atomic database function for replacing one complete daily plan. (Implemented in migration 2)
6. Add incremental refresh and realtime subscriptions after the online-first flow is verified.


## OA cached application upload

Run `migrations/202610100001_oa_application_cache.sql` in the same project's SQL Editor.
After a successful OA refresh, the shared desktop/mobile flow automatically uploads the updated Room cache using the existing Supabase sign-in. Failed OA refreshes do not upload. Upload errors preserve the successful local refresh and appear separately; Actions → Sync to server remains available for retries without fetching OA again. Devices must use the same Supabase account to update the same website cache.
Records are upserted by owner, OA account and RUN_ID in batches of 100. Cache rows with an unknown OA account are skipped with a visible count. Normalized fields include employee identity, application type/status, current step and handlers, process identifiers, dates, attachment names and swap fields. Raw OA HTML, signature blobs and attachment bytes are excluded.
Uploads update/insert records only; removing a local/OA record does not delete its remote copy. Upload time (`synced_at`) is not the OA fetch time. A partially failed upload may be safely retried. Employee portal reads need their own identity mapping and server-side access policies; this table currently allows only its authenticated owner.

## Gateway presence — first increment

Apply `migrations/202611170001_gateway_devices.sql` after the existing OA session
and submission migrations (`202610040001` through `202610040004`). Apply it in
the same Supabase project; creating the file does not deploy it.

The existing Windows Signed Forms worker temporarily hosts the reporter. After
Supabase sign-in, it registers a persistent device ID from
`~/.waha-oa-assistant/gateway-device-id` and reports every 20 seconds. Heartbeats
use database time; capability-check ages are also translated into database time.
The device belongs to the authenticated Supabase user. Other accounts cannot
read it or overwrite its heartbeat. No service-role key is used.

`GatewayDeviceService.listDevices()` supplies device status. Realtime changes
are refresh signals, not proof of readiness. `GatewayDevice.isOnline()` expires
presence after 60 seconds; `canSubmitFor()` additionally requires fresh checks,
the matching OA account, no active work, and verified executor readiness.
Unknown checks remain null. Consumers should refresh their time-based display
even if no Realtime event arrives: a power loss produces no final database write.
Use server-aligned time for these comparisons where available.

Read-only OA reachability/session checks run on the 60-second recovery cycle and
on Realtime work/session notifications, outside active submission work. An HTML
internet-login page does not pass the OA reachability check. Heartbeats continue
independently while jobs run. An unavailable Supabase connection naturally lets
the server heartbeat expire. Session cookies and credentials are never included
in device rows. Shared-session updates now wake the existing submission worker;
the worker still restores the requested account through its existing preflight.

This increment does not implement the standalone gateway, Wi-Fi/portal login,
desktop-lock/executor checks, a device-status screen, or a “check now” command.
Executor readiness therefore stays unknown. `enabled` controls presence reporting
only for now; enforcing device assignment/revocation before job claims belongs to
the gateway executor step. The existing submission queue's `needs_review`
behavior is unchanged; session-aware waiting without claiming a job is still to
be added in that step. No new automatic OA login is introduced.

Swap (flow 178) remains draft creation only; submission is manual. The automatic
submission allowlist remains 114, 127 and 165 in both app and SQL.

Deployment checks on Windows:

1. Sign into the same Supabase account and open Signed Forms. Verify a device row
   appears and `last_seen_at` advances approximately every 20 seconds.
2. With OA unreachable, verify `waha_reachable=false` while heartbeats continue.
3. With OA reachable but an expired session, verify `WAITING_FOR_OA_SESSION`.
4. Close the app or disconnect it; the consuming app must mark it offline after
   60 seconds without relying on another Realtime event.
5. Verify another Supabase account cannot read/update the device or use its UUID
   to take ownership. Setting `enabled=false` must stop heartbeat updates;
   heartbeat reporting must never re-enable the row.
