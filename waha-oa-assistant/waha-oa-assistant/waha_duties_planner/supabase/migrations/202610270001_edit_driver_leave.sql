-- Replace or remove a leave period in one transaction so failed edits retain the original.
create or replace function public.replace_driver_leave_period(
    p_driver_id bigint, p_original_start date, p_original_end date,
    p_start date, p_end date
) returns void
language plpgsql
security invoker
set search_path = public
as $$
begin
    if p_original_start is null or p_original_end is null or p_original_start > p_original_end then
        raise exception 'Invalid original leave period.';
    end if;
    if (p_start is null) <> (p_end is null) or p_start > p_end then
        raise exception 'Leave end date cannot be before the start date.';
    end if;
    perform id from public.waha_drivers where id = p_driver_id for update;
    if not found then raise exception 'This driver no longer exists.'; end if;
    -- Reject stale edits rather than silently removing a changed period.
    if (select count(*) from public.waha_driver_leaves
        where driver_id = p_driver_id and date between p_original_start and p_original_end)
        <> p_original_end - p_original_start + 1 then
        raise exception 'This leave period has changed. Refresh the planner and try again.';
    end if;
    if p_start is not null and exists (
        select 1 from public.waha_assignment_history
        where driver_id = p_driver_id and date between p_start and p_end
    ) then
        raise exception 'This driver has saved duties in the selected period. Remove those duties before registering leave.';
    end if;
    delete from public.waha_driver_leaves
    where driver_id = p_driver_id and date between p_original_start and p_original_end;
    if p_start is not null then
        insert into public.waha_driver_leaves (driver_id, date)
        select p_driver_id, p_start + day_offset
        from generate_series(0, p_end - p_start) as day_offset
        on conflict (driver_id, date) do nothing;
    end if;
end;
$$;
revoke all on function public.replace_driver_leave_period(bigint, date, date, date, date) from public;
grant execute on function public.replace_driver_leave_period(bigint, date, date, date, date) to authenticated;
