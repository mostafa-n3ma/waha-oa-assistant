begin;
create extension if not exists http with schema extensions;
create table public.oa_tracking_balance_cache (
 owner_id uuid not null references auth.users(id) on delete cascade,
 employee_id text not null references public.oa_tracking_employees(employee_id),
 balance_kind text not null check (balance_kind in ('leave','overtime')),
 result jsonb not null,
 checked_at timestamptz not null default now(),
 primary key(owner_id,employee_id,balance_kind)
);
alter table public.oa_tracking_balance_cache enable row level security;
revoke all on public.oa_tracking_balance_cache from anon,authenticated;

create function public.tracking_my_balance(p_browser_secret text,p_kind text) returns jsonb
language plpgsql security definer set search_path = '' as $$
declare r public.oa_tracking_access_requests; cookie_header text; response extensions.http_response;
 endpoint text; body text; root jsonb; result jsonb; recent public.oa_tracking_balance_cache;
 remaining numeric; used numeric; month_hours numeric; quarter_hours numeric; year_hours numeric;
begin
 if p_browser_secret is null or p_browser_secret !~ '^[a-f0-9]{64}$' or p_kind is null or p_kind not in ('leave','overtime') then raise exception 'Access denied'; end if;
 select * into r from public.oa_tracking_access_requests where browser_secret_hash=encode(sha256(convert_to(p_browser_secret,'UTF8')),'hex');
 if not found or r.status<>'approved' or r.session_expires_at<=now() or not exists(select 1 from public.oa_tracking_admins where user_id=r.approved_by) then raise exception 'Access denied'; end if;
 perform pg_advisory_xact_lock(hashtextextended(r.approved_by::text||r.employee_id||p_kind,0));
 select * into recent from public.oa_tracking_balance_cache where owner_id=r.approved_by and employee_id=r.employee_id and balance_kind=p_kind;
 if found and recent.checked_at>now()-interval '30 seconds' then return recent.result; end if;
 -- Only an OA session belonging to the approving admin is used. No cookie is returned.
 select string_agg(c.key||'='||c.value,'; ') into cookie_header
 from (select s.cookies from public.oa_session_sync s where s.owner_id=r.approved_by
 order by exists(select 1 from public.oa_application_cache a where a.owner_id=s.owner_id and a.oa_username=s.oa_username and a.employee_id=r.employee_id) desc,s.updated_at desc limit 1) session
 cross join lateral jsonb_each_text(session.cookies) c
 where c.key ~ '^[A-Za-z0-9_-]+$' and c.value !~ '[;\r\n]';
 if cookie_header is null or cookie_header='' then
  return jsonb_build_object('error','OA session is unavailable. Ask the administrator to sign in to OA and sync the session.');
 end if;
 if r.employee_id !~ '^[0-9]+$' then raise exception 'Invalid employee ID'; end if;
 endpoint := case when p_kind='leave' then 'https://oa.petroalwaha.com/general/get_local_staff_remaining_annual_leave_day.ajax.php' else 'https://oa.petroalwaha.com/general/getOvertimeAccumulatedDuration.php' end;
 body := 'employees_name_id='||r.employee_id||'&run_id='||case when p_kind='overtime' then '&flow_id=127' else '' end;
 begin
  perform extensions.http_set_curlopt('CURLOPT_TIMEOUT_MS','10000');
  perform extensions.http_set_curlopt('CURLOPT_CONNECTTIMEOUT_MS','5000');
  perform extensions.http_set_curlopt('CURLOPT_FOLLOWLOCATION','0');
  perform extensions.http_set_curlopt('CURLOPT_SSL_VERIFYPEER','1');
  perform extensions.http_set_curlopt('CURLOPT_SSL_VERIFYHOST','2');
  select * into response from extensions.http((
   'POST',endpoint,array[extensions.http_header('Cookie',cookie_header),extensions.http_header('Accept','application/json')],
   'application/x-www-form-urlencoded',body
  )::extensions.http_request);
  if response.status<>200 then raise exception 'OA request failed'; end if;
  root := response.content::jsonb;
  if p_kind='leave' then
   remaining := (root->>'remaining_annual_leave')::numeric; used := (root->>'this_year_annual_leave')::numeric;
   if remaining is null or used is null then raise exception 'Missing OA balance'; end if;
   result := jsonb_build_object('kind',p_kind,'remaining_days',remaining,'used_this_year',used,'checked_at',now());
  else
   month_hours := (root->>'this_month_overtime_hour')::numeric;
   quarter_hours := (root->>'this_90_day_overtime_hour')::numeric;
   year_hours := (root->>'this_year_overtime_hour')::numeric;
   if month_hours is null or quarter_hours is null or year_hours is null then raise exception 'Missing OA balance'; end if;
   result := jsonb_build_object('kind',p_kind,'month_hours',month_hours,'last_90_days_hours',quarter_hours,'year_hours',year_hours,
    'remaining_90_days_hours',greatest(0,40-quarter_hours),'remaining_year_hours',greatest(0,120-year_hours),'checked_at',now());
  end if;
 exception when others then
  -- Never expose network errors, raw OA responses, cookies, or statements to clients.
  result := jsonb_build_object('error','Could not check OA balance. Ask the administrator to sign in to OA again, then retry.');
 end;
 insert into public.oa_tracking_balance_cache(owner_id,employee_id,balance_kind,result)
 values(r.approved_by,r.employee_id,p_kind,result)
 on conflict(owner_id,employee_id,balance_kind) do update set result=excluded.result,checked_at=now();
 return result;
end;
$$;
revoke all on function public.tracking_my_balance(text,text) from public;
grant execute on function public.tracking_my_balance(text,text) to anon,authenticated;
commit;
