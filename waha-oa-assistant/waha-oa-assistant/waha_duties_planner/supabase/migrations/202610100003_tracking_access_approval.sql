begin;

-- Browser secrets are never readable by employees or administrators.
create table public.oa_tracking_access_requests (
 id uuid primary key default gen_random_uuid(),
 employee_id text not null references public.oa_tracking_employees(employee_id),
 browser_secret_hash text not null unique,
 reference_code text not null check (reference_code ~ '^[0-9]{4}$'),
 status text not null default 'pending' check (status in ('pending','approved','rejected','expired','revoked')),
 created_at timestamptz not null default now(),
 expires_at timestamptz not null default now() + interval '10 minutes',
 decided_at timestamptz,
 approved_by uuid references auth.users(id),
 session_expires_at timestamptz
);
create unique index tracking_pending_reference on public.oa_tracking_access_requests(reference_code) where status = 'pending';
create index tracking_requests_created on public.oa_tracking_access_requests(created_at desc);
alter table public.oa_tracking_access_requests enable row level security;
revoke all on public.oa_tracking_access_requests from anon, authenticated;

-- The public dropdown intentionally exposes only employee identifiers and names.
create function public.tracking_employee_choices() returns table(employee_id text, employee_name text)
language sql security definer set search_path = '' as $$
 select e.employee_id, e.employee_name from public.oa_tracking_employees e order by e.employee_name;
$$;

create function public.tracking_request_access(p_employee_id text, p_browser_secret text) returns jsonb
language plpgsql security definer set search_path = '' as $$
declare r public.oa_tracking_access_requests; secret_hash text; code text; attempt integer;
begin
 if p_browser_secret is null or p_browser_secret !~ '^[a-f0-9]{64}$' then raise exception 'Invalid browser secret'; end if;
 secret_hash := encode(sha256(convert_to(p_browser_secret, 'UTF8')), 'hex');
 -- Serialize reference allocation and request-cap checks, including concurrent requests.
 perform pg_advisory_xact_lock(178216234);
 update public.oa_tracking_access_requests set status='expired' where status='pending' and expires_at <= now();
 select * into r from public.oa_tracking_access_requests where browser_secret_hash=secret_hash;
 if found then
  if r.employee_id <> p_employee_id then raise exception 'Request employee cannot be changed'; end if;
  return jsonb_build_object('reference',r.reference_code,'status',r.status,'expires_at',r.expires_at);
 end if;
 if not exists(select 1 from public.oa_tracking_employees where employee_id=p_employee_id) then raise exception 'Employee not found'; end if;
 if (select count(*) from public.oa_tracking_access_requests where status='pending') >= 500 then raise exception 'Too many pending requests. Please try later.'; end if;
 for attempt in 1..100 loop
  code := lpad(floor(random()*10000)::integer::text,4,'0');
  if not exists(select 1 from public.oa_tracking_access_requests where reference_code=code and status='pending') then exit; end if;
 end loop;
 insert into public.oa_tracking_access_requests(employee_id,browser_secret_hash,reference_code)
 values(p_employee_id,secret_hash,code) returning * into r;
 return jsonb_build_object('reference',r.reference_code,'status',r.status,'expires_at',r.expires_at);
end;
$$;

create function public.tracking_check_access(p_browser_secret text) returns jsonb
language plpgsql security definer set search_path = '' as $$
declare r public.oa_tracking_access_requests; employee_name text;
begin
 if p_browser_secret is null or p_browser_secret !~ '^[a-f0-9]{64}$' then return jsonb_build_object('status','unknown'); end if;
 select * into r from public.oa_tracking_access_requests
 where browser_secret_hash=encode(sha256(convert_to(p_browser_secret,'UTF8')),'hex');
 if not found then return jsonb_build_object('status','unknown'); end if;
 if (r.status='pending' and r.expires_at<=now()) or (r.status='approved' and r.session_expires_at<=now()) then
  update public.oa_tracking_access_requests set status='expired' where id=r.id returning * into r;
 end if;
 select e.employee_name into employee_name from public.oa_tracking_employees e where e.employee_id=r.employee_id;
 return jsonb_build_object('status',r.status,'reference',r.reference_code,'employee_name',employee_name,'expires_at',r.expires_at,'session_expires_at',r.session_expires_at);
end;
$$;

create function public.tracking_admin_requests() returns jsonb
language plpgsql security definer set search_path = '' as $$
begin
 if not exists(select 1 from public.oa_tracking_admins where user_id=auth.uid()) then raise exception 'Administrator access required'; end if;
 update public.oa_tracking_access_requests set status='expired' where
 (status='pending' and expires_at<=now()) or (status='approved' and session_expires_at<=now());
 return coalesce((select jsonb_agg(to_jsonb(q)) from (
  select r.id,r.employee_id,e.employee_name,r.reference_code,r.status,r.created_at,r.expires_at,r.session_expires_at,
   (r.status='pending' or r.approved_by=auth.uid()) as can_manage
  from public.oa_tracking_access_requests r join public.oa_tracking_employees e using(employee_id)
  order by (r.status='pending') desc,r.created_at desc limit 500
 )q),'[]'::jsonb);
end;
$$;

create function public.tracking_decide_access(p_request_id uuid,p_decision text) returns void
language plpgsql security definer set search_path = '' as $$
declare r public.oa_tracking_access_requests;
begin
 if not exists(select 1 from public.oa_tracking_admins where user_id=auth.uid()) then raise exception 'Administrator access required'; end if;
 if p_decision not in ('approve','reject','revoke') or p_decision is null then raise exception 'Invalid decision'; end if;
 select * into r from public.oa_tracking_access_requests where id=p_request_id for update;
 if not found then raise exception 'Request not found'; end if;
 if p_decision='revoke' then
  if r.status<>'approved' or r.approved_by<>auth.uid() then raise exception 'You can only revoke your own approved sessions'; end if;
  update public.oa_tracking_access_requests set status='revoked',decided_at=now() where id=r.id;
 else
  if r.status<>'pending' or r.expires_at<=now() then raise exception 'Request is no longer pending'; end if;
  update public.oa_tracking_access_requests set status=case when p_decision='approve' then 'approved' else 'rejected' end,
   approved_by=auth.uid(),decided_at=now(),session_expires_at=case when p_decision='approve' then now()+interval '90 days' else null end
  where id=r.id;
 end if;
end;
$$;

-- Capability-scoped read: never trust a browser-supplied employee or owner ID.
create function public.tracking_my_applications(p_browser_secret text) returns jsonb
language plpgsql security definer set search_path = '' as $$
declare r public.oa_tracking_access_requests;
begin
 if p_browser_secret is null or p_browser_secret !~ '^[a-f0-9]{64}$' then raise exception 'Access denied'; end if;
 select * into r from public.oa_tracking_access_requests where
 browser_secret_hash=encode(sha256(convert_to(p_browser_secret,'UTF8')),'hex');
 if not found or r.status<>'approved' or r.session_expires_at<=now() or not exists(
  select 1 from public.oa_tracking_admins where user_id=r.approved_by
 ) then raise exception 'Access denied'; end if;
 return coalesce((select jsonb_agg(to_jsonb(q)) from (
  select a.run_id,a.application_type,a.bucket,a.synced_at,
   a.payload->>'work_name' as title,a.payload->>'current_step' as current_step,
   a.payload->>'current_user' as current_user,a.payload->>'application_date' as application_date,
   a.payload->'activity_periods' as activity_periods,a.payload->'swap' as swap
  from public.oa_application_cache a
  where a.employee_id=r.employee_id and a.owner_id=r.approved_by
  order by a.synced_at desc,a.run_id desc
 )q),'[]'::jsonb);
end;
$$;

create function public.tracking_end_access(p_browser_secret text) returns void
language sql security definer set search_path = '' as $$
 update public.oa_tracking_access_requests set status='revoked',decided_at=now()
 where browser_secret_hash=encode(sha256(convert_to(p_browser_secret,'UTF8')),'hex') and status in ('pending','approved');
$$;
revoke all on function public.tracking_end_access(text) from public;
grant execute on function public.tracking_end_access(text) to anon,authenticated;

revoke all on function public.tracking_employee_choices() from public;
revoke all on function public.tracking_request_access(text,text) from public;
revoke all on function public.tracking_check_access(text) from public;
revoke all on function public.tracking_admin_requests() from public;
revoke all on function public.tracking_decide_access(uuid,text) from public;
revoke all on function public.tracking_my_applications(text) from public;
grant execute on function public.tracking_employee_choices(),public.tracking_request_access(text,text),public.tracking_check_access(text),public.tracking_my_applications(text) to anon,authenticated;
grant execute on function public.tracking_admin_requests(),public.tracking_decide_access(uuid,text) to authenticated;
commit;
