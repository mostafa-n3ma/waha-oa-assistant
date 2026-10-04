# Remote OA submission requests

## Setup

Apply `waha_duties_planner/supabase/migrations/202610040001_oa_session_sync.sql`, `202610040002_oa_submission_queue.sql`, `202610040003_oa_submission_status_details.sql`, then `202610040004_oa_submission_realtime.sql` to the same Supabase project used by Car Daily Planner. Run only migrations not yet applied, in order. The last migration adds the queue table to Supabase Realtime's publication. Rebuild the phone, Mac, and Windows Signed Forms apps. Sign into the same Supabase account in OA assistance on each device. Keep Windows Signed Forms open in the logged-in, unlocked Windows desktop session with its working IE Mode and ActiveX setup.

## Flow

1. Create and save a draft on phone or Mac. Let the dashboard refresh OA, then open its annual leave, overtime, or urgent-work TODO list.
2. Tap **Submit via Windows** on the draft and confirm. The app inserts a request with the OA account, requesting device, `RUN_ID`, and `FLOW_ID`. Application details remain in OA and the local Room cache; they are not synchronized through Supabase.
3. Windows Signed Forms keeps one Supabase Realtime WebSocket subscription open for new queue rows. An insert wakes it, and one worker atomically claims the oldest queued request. It also checks the queue on connection and every five minutes as a recovery path for missed notifications or disconnects.
4. Windows validates its OA session, refreshes its application list directly from OA, and submits only if the requested application is still in TODO with the same account and flow ID. The submit agent receives the fresh workflow identifiers and performs the real IE Mode/ActiveX submission. A claimed request does not show a second Windows confirmation; the confirmation happened on the requesting device.
5. The worker records `succeeded` or `needs_review` and an error message in Supabase. Open **Actions → Submission requests** on phone, Mac, or Windows to see Requested, In progress, Submitted, or Needs review. The list refreshes every five seconds while open. Refreshing the OA application list later shows the workflow's actual state.

The queue rejects a second active request for the same account and application. If Windows crashes after claiming a request, it remains `running`; if processing fails, it becomes `needs_review`. Neither is retried automatically because OA submission might already have happened. Inspect OA and the row before deciding whether to make another request. A database status is an operational record; OA remains authoritative for whether the workflow advanced.

## Limitations to verify on the real system

- The migration has been written but has not been applied to the live Supabase project.
- A complete phone-to-Windows request and IE Mode submission has not been run against live OA.
- The Windows machine must remain awake, logged in, and unlocked. The worker stops when the Windows Signed Forms app closes.
- The Windows tool's generic submission flow has been compiled for annual leave, overtime, and urgent work, but each OA flow needs a live end-to-end test.
