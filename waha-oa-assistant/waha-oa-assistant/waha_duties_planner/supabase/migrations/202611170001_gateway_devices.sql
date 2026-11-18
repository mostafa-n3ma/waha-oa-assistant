-- Presence is server-timestamped. A Realtime connection alone is not readiness.
create table public.gateway_devices (
    id uuid primary key,
    owner_id uuid not null references auth.users(id) on delete cascade,
    name text not null check (length(btrim(name)) between 1 and 80),
    enabled boolean not null default true,
    app_version text not null check (length(app_version) between 1 and 80),
    last_seen_at timestamptz not null default now(),
    checks_at timestamptz,
    waha_reachable boolean,
    oa_session_ready boolean,
    executor_ready boolean,
    oa_username text check (length(oa_username) <= 100),
    busy boolean not null default false,
    last_error_code text check (length(last_error_code) <= 80)
);

create index gateway_devices_owner on public.gateway_devices(owner_id);
alter table public.gateway_devices enable row level security;
create policy gateway_devices_owner_read on public.gateway_devices
    for select to authenticated using (owner_id = (select auth.uid()));
create policy gateway_devices_owner_enable on public.gateway_devices
    for update to authenticated using (owner_id = (select auth.uid()))
    with check (owner_id = (select auth.uid()));
revoke all on public.gateway_devices from anon, authenticated;
grant select, update(enabled) on public.gateway_devices to authenticated;

-- Clients cannot supply owner_id/last_seen_at or re-enable a disabled device.
create function public.report_gateway_heartbeat(
    p_device_id uuid, p_name text, p_app_version text,
    p_checks_age_seconds integer default null,
    p_waha_reachable boolean default null,
    p_oa_session_ready boolean default null,
    p_executor_ready boolean default null,
    p_oa_username text default null,
    p_busy boolean default false,
    p_last_error_code text default null
) returns setof public.gateway_devices
language plpgsql security definer set search_path = '' as $$
begin
    if auth.uid() is null then
        raise exception 'Authentication required' using errcode = '42501';
    end if;
    if p_checks_age_seconds < 0 or p_checks_age_seconds > 86400 then
        raise exception 'Invalid check age';
    end if;
    return query
    insert into public.gateway_devices as device (
        id, owner_id, name, app_version, last_seen_at, checks_at,
        waha_reachable, oa_session_ready, executor_ready, oa_username, busy, last_error_code
    ) values (
        p_device_id, auth.uid(), btrim(p_name), p_app_version, now(), now() - p_checks_age_seconds * interval '1 second',
        p_waha_reachable, p_oa_session_ready, p_executor_ready, p_oa_username, p_busy, p_last_error_code
    ) on conflict (id) do update set
        name = excluded.name, app_version = excluded.app_version,
        last_seen_at = now(), checks_at = excluded.checks_at,
        waha_reachable = excluded.waha_reachable,
        oa_session_ready = excluded.oa_session_ready,
        executor_ready = excluded.executor_ready,
        oa_username = excluded.oa_username, busy = excluded.busy,
        last_error_code = excluded.last_error_code
    where device.owner_id = auth.uid() and device.enabled
    returning device.*;
end;
$$;
revoke all on function public.report_gateway_heartbeat(uuid,text,text,integer,boolean,boolean,boolean,text,boolean,text) from public;
grant execute on function public.report_gateway_heartbeat(uuid,text,text,integer,boolean,boolean,boolean,text,boolean,text) to authenticated;

-- Shared-session updates wake workers; polling remains the recovery path.
do $$
declare table_name text;
begin
    if not exists (select 1 from pg_publication where pubname = 'supabase_realtime') then
        create publication supabase_realtime;
    end if;
    foreach table_name in array array['gateway_devices', 'oa_session_sync'] loop
        if not exists (
            select 1 from pg_publication_tables
            where pubname = 'supabase_realtime' and schemaname = 'public'
              and tablename = table_name
        ) then
            execute format('alter publication supabase_realtime add table public.%I', table_name);
        end if;
    end loop;
end;
$$;
