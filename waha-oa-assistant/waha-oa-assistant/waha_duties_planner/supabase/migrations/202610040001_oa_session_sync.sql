-- OA browser sessions shared by one Supabase user across their devices.
-- Apply this migration to the same Supabase project used by Car Daily Planner.
create table public.oa_session_sync (
    owner_id uuid not null default auth.uid() references auth.users(id) on delete cascade,
    oa_username text not null check (btrim(oa_username) <> ''),
    cookies jsonb not null check (jsonb_typeof(cookies) = 'object'),
    updated_at timestamptz not null default now(),
    primary key (owner_id, oa_username)
);

create or replace function public.touch_oa_session_sync()
returns trigger language plpgsql set search_path = '' as $$
begin
    new.updated_at = now();
    return new;
end;
$$;

create trigger touch_oa_session_sync_before_update
    before update on public.oa_session_sync
    for each row execute function public.touch_oa_session_sync();

alter table public.oa_session_sync enable row level security;

create policy oa_session_sync_owner_select on public.oa_session_sync
    for select to authenticated using (owner_id = (select auth.uid()));
create policy oa_session_sync_owner_insert on public.oa_session_sync
    for insert to authenticated with check (owner_id = (select auth.uid()));
create policy oa_session_sync_owner_update on public.oa_session_sync
    for update to authenticated
    using (owner_id = (select auth.uid()))
    with check (owner_id = (select auth.uid()));
create policy oa_session_sync_owner_delete on public.oa_session_sync
    for delete to authenticated using (owner_id = (select auth.uid()));

grant select, insert, update, delete on public.oa_session_sync to authenticated;

comment on table public.oa_session_sync is
    'Current OA browser cookies for one Supabase user and OA username. Cookies are live OA credentials.';
