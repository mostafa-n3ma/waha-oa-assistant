begin;
-- Compare actual leave/work/rest dates; use creation date only when activity dates are absent.
create function public.tracking_activity_in_period(p_payload jsonb,p_start date,p_end date) returns boolean
language plpgsql immutable set search_path = '' as $$
declare activity jsonb; first_day text; last_day text; has_dates boolean := false; field text;
begin
 for activity in select value from jsonb_array_elements(case when jsonb_typeof(p_payload->'activity_periods')='array' then p_payload->'activity_periods' else '[]'::jsonb end) loop
  first_day := activity->>'start'; last_day := coalesce(activity->>'end',first_day);
  if first_day ~ '^\d{4}-\d{2}-\d{2}$' and last_day ~ '^\d{4}-\d{2}-\d{2}$' then
   has_dates := true;
   if first_day<=p_end::text and last_day>=p_start::text then return true; end if;
  end if;
 end loop;
 foreach field in array array['work','rest'] loop
  first_day := p_payload->'swap'->>(field||'_start'); last_day := coalesce(p_payload->'swap'->>(field||'_end'),first_day);
  if first_day ~ '^\d{4}-\d{2}-\d{2}$' and last_day ~ '^\d{4}-\d{2}-\d{2}$' then
   has_dates := true;
   if first_day<=p_end::text and last_day>=p_start::text then return true; end if;
  end if;
 end loop;
 if has_dates then return false; end if;
 first_day := p_payload->>'application_date';
 return coalesce(first_day ~ '^\d{4}-\d{2}-\d{2}$' and first_day>=p_start::text and first_day<=p_end::text,false);
end;
$$;
revoke all on function public.tracking_activity_in_period(jsonb,date,date) from public;

create or replace function public.tracking_my_applications(p_browser_secret text) returns jsonb
language plpgsql security definer set search_path = '' as $$
declare r public.oa_tracking_access_requests; period_start date; period_end date; today date;
begin
 if p_browser_secret is null or p_browser_secret !~ '^[a-f0-9]{64}$' then raise exception 'Access denied'; end if;
 select * into r from public.oa_tracking_access_requests where
 browser_secret_hash=encode(sha256(convert_to(p_browser_secret,'UTF8')),'hex');
 if not found or r.status<>'approved' or r.session_expires_at<=now() or not exists(
  select 1 from public.oa_tracking_admins where user_id=r.approved_by
 ) then raise exception 'Access denied'; end if;
 today := (now() at time zone 'Asia/Baghdad')::date;
 period_start := date_trunc('month',today)::date + 25;
 if today < period_start then period_start := (period_start - interval '1 month')::date; end if;
 period_end := (period_start + interval '1 month' - interval '1 day')::date;
 return coalesce((select jsonb_agg(to_jsonb(q)) from (
  select a.run_id,a.application_type,a.bucket,a.synced_at,
   a.payload->>'work_name' as title,a.payload->>'current_step' as current_step,
   a.payload->>'current_user' as current_user,a.payload->>'application_date' as application_date,
   a.payload->'activity_periods' as activity_periods,a.payload->'swap' as swap
  from public.oa_application_cache a
  where a.employee_id=r.employee_id and a.owner_id=r.approved_by
   and public.tracking_activity_in_period(a.payload,period_start,period_end)
  order by a.synced_at desc,a.run_id desc
 )q),'[]'::jsonb);
end;
$$;

commit;
