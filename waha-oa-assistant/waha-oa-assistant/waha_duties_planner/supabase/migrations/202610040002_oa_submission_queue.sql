-- One authenticated user can request an OA submission from another device.
-- A Windows worker claims each queued request exactly once. Interrupted jobs
-- remain running for manual review because the OA side effect may have happened.
create table public.oa_submission_requests (
    id uuid primary key default gen_random_uuid(),
    owner_id uuid not null default auth.uid() references auth.users(id) on delete cascade,
    oa_username text not null check (btrim(oa_username) <> ''),
    run_id text not null check (btrim(run_id) <> ''),
    flow_id text not null check (flow_id in ('114', '127', '165')),
    status text not null default 'queued' check (status in ('queued', 'running', 'succeeded', 'failed', 'needs_review')),
    requested_at timestamptz not null default now(),
    claimed_at timestamptz,
    finished_at timestamptz,
    error_message text
);

create unique index oa_submission_one_active_per_application
    on public.oa_submission_requests (owner_id, oa_username, run_id)
    where status in ('queued', 'running', 'needs_review');

create index oa_submission_pending_order
    on public.oa_submission_requests (owner_id, requested_at)
    where status = 'queued';

alter table public.oa_submission_requests enable row level security;
create policy oa_submission_owner_select on public.oa_submission_requests
    for select to authenticated using (owner_id = (select auth.uid()));
create policy oa_submission_owner_insert on public.oa_submission_requests
    for insert to authenticated
    with check (owner_id = (select auth.uid()) and status = 'queued');
create policy oa_submission_owner_update on public.oa_submission_requests
    for update to authenticated
    using (owner_id = (select auth.uid()))
    with check (owner_id = (select auth.uid()));
grant select, insert, update on public.oa_submission_requests to authenticated;

create or replace function public.claim_next_oa_submission()
returns setof public.oa_submission_requests
language sql security invoker set search_path = '' as $$
    update public.oa_submission_requests
    set status = 'running', claimed_at = now()
    where id = (
        select id from public.oa_submission_requests
        where owner_id = auth.uid() and status = 'queued'
        order by requested_at, id
        for update skip locked
        limit 1
    )
    returning *;
$$;

revoke all on function public.claim_next_oa_submission() from public;
grant execute on function public.claim_next_oa_submission() to authenticated;
