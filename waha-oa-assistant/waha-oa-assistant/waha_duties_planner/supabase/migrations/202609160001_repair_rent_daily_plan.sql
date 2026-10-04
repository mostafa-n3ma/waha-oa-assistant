-- Repair deployments where replace_daily_plan accepted p_rent but did not persist
-- the rent rows. The function remains atomic and now verifies both insert counts.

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
declare
    expected_waha integer;
    expected_rent integer;
    inserted_waha integer;
    inserted_rent integer;
begin
    if jsonb_typeof(coalesce(p_waha, '[]'::jsonb)) <> 'array'
        or jsonb_typeof(coalesce(p_rent, '[]'::jsonb)) <> 'array' then
        raise exception 'Daily plan payloads must be JSON arrays.';
    end if;

    expected_waha := jsonb_array_length(coalesce(p_waha, '[]'::jsonb));
    expected_rent := jsonb_array_length(coalesce(p_rent, '[]'::jsonb));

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
    get diagnostics inserted_waha = row_count;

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
    get diagnostics inserted_rent = row_count;

    if inserted_waha <> expected_waha or inserted_rent <> expected_rent then
        raise exception 'Daily plan save count mismatch (Waha %/%, rent %/%).',
            inserted_waha, expected_waha, inserted_rent, expected_rent;
    end if;
end;
$$;

revoke all on function public.replace_daily_plan(date, jsonb, jsonb) from public;
grant execute on function public.replace_daily_plan(date, jsonb, jsonb) to authenticated;

notify pgrst, 'reload schema';
