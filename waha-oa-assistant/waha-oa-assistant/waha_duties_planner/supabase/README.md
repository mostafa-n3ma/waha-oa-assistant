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
