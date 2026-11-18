begin;
-- The assistance apps publish successful snapshots. Public browsers only read them.
grant select, insert, update on public.oa_tracking_balance_cache to authenticated;
create policy balance_cache_owner_read on public.oa_tracking_balance_cache for select to authenticated using (owner_id = (select auth.uid()));
create policy balance_cache_owner_insert on public.oa_tracking_balance_cache for insert to authenticated with check (owner_id = (select auth.uid()) and not (result ? 'error'));
create policy balance_cache_owner_update on public.oa_tracking_balance_cache for update to authenticated using (owner_id = (select auth.uid())) with check (owner_id = (select auth.uid()) and not (result ? 'error'));
delete from public.oa_tracking_balance_cache where result ? 'error';

create or replace function public.tracking_my_balances(p_browser_secret text) returns jsonb
language plpgsql security definer set search_path = '' as $$
declare r public.oa_tracking_access_requests; leaves jsonb; overtime jsonb;
begin
 if p_browser_secret is null or p_browser_secret !~ '^[a-f0-9]{64}$' then raise exception 'Access denied'; end if;
 select * into r from public.oa_tracking_access_requests where browser_secret_hash = encode(sha256(convert_to(p_browser_secret,'UTF8')),'hex');
 if not found or r.status <> 'approved' or r.session_expires_at <= now() or not exists(select 1 from public.oa_tracking_admins where user_id = r.approved_by) then raise exception 'Access denied'; end if;
 select result || jsonb_build_object('checked_at', checked_at) into leaves from public.oa_tracking_balance_cache
 where owner_id = r.approved_by and employee_id = r.employee_id and balance_kind = 'leave' and not (result ? 'error');
 select result || jsonb_build_object('checked_at', checked_at) into overtime from public.oa_tracking_balance_cache
 where owner_id = r.approved_by and employee_id = r.employee_id and balance_kind = 'overtime' and not (result ? 'error');
 return jsonb_build_object('leave', leaves, 'overtime', overtime);
end;
$$;
revoke all on function public.tracking_my_balances(text) from public;
grant execute on function public.tracking_my_balances(text) to anon, authenticated;

-- Old clients can no longer trigger a live OA call either.
create or replace function public.tracking_my_balance(p_browser_secret text, p_kind text) returns jsonb
language plpgsql security definer set search_path = '' as $$
declare balances jsonb;
begin
 if p_kind is null or p_kind not in ('leave','overtime') then raise exception 'Invalid balance type'; end if;
 balances := public.tracking_my_balances(p_browser_secret);
 return coalesce(nullif(balances -> p_kind, 'null'::jsonb), jsonb_build_object('error','Balance has not been synced yet.'));
end;
$$;
revoke all on function public.tracking_my_balance(text,text) from public;
grant execute on function public.tracking_my_balance(text,text) to anon, authenticated;
commit;
