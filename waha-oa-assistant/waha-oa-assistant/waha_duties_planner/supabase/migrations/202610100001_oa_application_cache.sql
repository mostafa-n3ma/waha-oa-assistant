begin;
-- Manual upload of normalized OA cache. No employee/public access is granted.
create table public.oa_application_cache (
    owner_id uuid not null default auth.uid() references auth.users(id) on delete cascade,
    oa_username text not null check (btrim(oa_username) <> ''),
    run_id text not null check (btrim(run_id) <> ''),
    flow_id text not null,
    employee_id text,
    employee_name text,
    application_type text not null,
    bucket text not null check (bucket in ('TODO', 'TRACKING', 'HAVE_DONE')),
    payload jsonb not null check (jsonb_typeof(payload) = 'object'),
    synced_at timestamptz not null default now(),
    primary key (owner_id, oa_username, run_id)
);
create index oa_application_cache_employee on public.oa_application_cache(owner_id, employee_id);
create index oa_application_cache_status on public.oa_application_cache(owner_id, application_type, bucket);
create function public.touch_oa_application_cache() returns trigger
language plpgsql set search_path = '' as $$
begin new.synced_at = now(); return new; end;
$$;
create trigger touch_oa_application_cache before update on public.oa_application_cache
for each row execute function public.touch_oa_application_cache();
alter table public.oa_application_cache enable row level security;
create policy oa_application_cache_owner_select on public.oa_application_cache
for select to authenticated using (owner_id = (select auth.uid()));
create policy oa_application_cache_owner_insert on public.oa_application_cache
for insert to authenticated with check (owner_id = (select auth.uid()));
create policy oa_application_cache_owner_update on public.oa_application_cache
for update to authenticated using (owner_id = (select auth.uid())) with check (owner_id = (select auth.uid()));
revoke all on public.oa_application_cache from anon;
grant select, insert, update on public.oa_application_cache to authenticated;
comment on table public.oa_application_cache is 'Manually uploaded OA cache. Upsert only; no remote deletion or OA fetching. Employee portal access requires separate verified identity policies.';

commit;
