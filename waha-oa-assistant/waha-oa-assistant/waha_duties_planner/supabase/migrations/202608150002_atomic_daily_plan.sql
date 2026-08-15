-- Atomically replace both WAHA and rent history for one planner date.
-- Runs with the authenticated caller's privileges, so table RLS still applies.

create or replace function public.validate_waha_assignment_day()
returns trigger
language plpgsql
set search_path = ''
as $$
declare
    government_holiday boolean;
    iso_day integer;
begin
    government_holiday := exists (
        select 1 from public.planner_holidays holiday where holiday.date = new.date
    );
    iso_day := extract(isodow from new.date);

    if government_holiday and new.duty_type <> 'OVERTIME' then
        raise exception 'A government holiday accepts Waha overtime assignments only.';
    end if;

    if not government_holiday and iso_day not in (5, 6) and new.duty_type = 'OVERTIME' then
        raise exception 'Waha overtime is allowed only on Friday, Saturday, or a government holiday.';
    end if;

    if exists (
        select 1
        from public.waha_driver_leaves driver_leave
        where driver_leave.driver_id = new.driver_id
          and driver_leave.date = new.date
    ) then
        raise exception 'The selected Waha driver has approved leave on this date.';
    end if;

    return new;
end;
$$;

create or replace function public.replace_daily_plan(
    p_date date,
    p_waha jsonb,
    p_rent jsonb
)
returns void
language plpgsql
security invoker
set search_path = ''
as $$
begin
    if jsonb_typeof(coalesce(p_waha, '[]'::jsonb)) <> 'array'
        or jsonb_typeof(coalesce(p_rent, '[]'::jsonb)) <> 'array' then
        raise exception 'Daily plan payloads must be JSON arrays.';
    end if;

    delete from public.waha_assignment_history where date = p_date;
    delete from public.rent_assignment_history where date = p_date;

    insert into public.waha_assignment_history (
        driver_id,
        driver_waha_id_snapshot,
        driver_name_snapshot,
        date,
        car_id,
        car_plate_snapshot,
        car_type_snapshot,
        used_by,
        destination,
        duty_type
    )
    select
        item.driver_id,
        item.driver_waha_id_snapshot,
        item.driver_name_snapshot,
        p_date,
        item.car_id,
        item.car_plate_snapshot,
        item.car_type_snapshot::public.waha_car_type,
        item.used_by,
        item.destination,
        item.duty_type::public.waha_duty_type
    from jsonb_to_recordset(coalesce(p_waha, '[]'::jsonb)) as item(
        driver_id bigint,
        driver_waha_id_snapshot text,
        driver_name_snapshot text,
        car_id bigint,
        car_plate_snapshot text,
        car_type_snapshot text,
        used_by text,
        destination text,
        duty_type text
    );

    insert into public.rent_assignment_history (
        driver_id,
        driver_name_snapshot,
        car_plate_snapshot,
        date,
        used_by,
        destination,
        duty_status,
        duty_type
    )
    select
        item.driver_id,
        item.driver_name_snapshot,
        item.car_plate_snapshot,
        p_date,
        item.used_by,
        item.destination,
        item.duty_status::public.rent_duty_status,
        case
            when item.duty_type is null then null
            else item.duty_type::public.rent_duty_type
        end
    from jsonb_to_recordset(coalesce(p_rent, '[]'::jsonb)) as item(
        driver_id bigint,
        driver_name_snapshot text,
        car_plate_snapshot text,
        used_by text,
        destination text,
        duty_status text,
        duty_type text
    );
end;
$$;

revoke all on function public.replace_daily_plan(date, jsonb, jsonb) from public;
grant execute on function public.replace_daily_plan(date, jsonb, jsonb) to authenticated;
