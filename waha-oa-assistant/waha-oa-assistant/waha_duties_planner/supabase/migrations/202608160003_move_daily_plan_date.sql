-- Move a complete saved plan to a different date in one transaction.
-- Runs with the authenticated caller's privileges, so table RLS still applies.

create or replace function public.move_daily_plan_date(
    p_from_date date,
    p_to_date date
)
returns void
language plpgsql
security invoker
set search_path = ''
as $$
begin
    if p_from_date = p_to_date then
        raise exception 'Choose a different date for this plan.';
    end if;

    if not exists (
        select 1 from public.waha_assignment_history where date = p_from_date
        union all
        select 1 from public.rent_assignment_history where date = p_from_date
    ) then
        raise exception 'No saved plan exists on the original date.';
    end if;

    if exists (
        select 1 from public.waha_assignment_history where date = p_to_date
        union all
        select 1 from public.rent_assignment_history where date = p_to_date
    ) then
        raise exception 'A saved plan already exists on the selected date.';
    end if;

    update public.waha_assignment_history
    set date = p_to_date
    where date = p_from_date;

    update public.rent_assignment_history
    set date = p_to_date
    where date = p_from_date;
end;
$$;

revoke all on function public.move_daily_plan_date(date, date) from public;
grant execute on function public.move_daily_plan_date(date, date) to authenticated;
