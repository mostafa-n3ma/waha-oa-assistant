-- Preserve incomplete/conflicting Google Sheet history without weakening validation
-- for plans created by the new app.

begin;

-- The legacy sheet does not contain Waha driver phone numbers. Empty text records
-- that absence honestly and can be completed later in Settings.
alter table public.waha_drivers
    drop constraint if exists waha_drivers_phone_check;

alter table public.waha_assignment_history
    add column if not exists legacy_import boolean not null default false;

alter table public.rent_assignment_history
    add column if not exists legacy_import boolean not null default false;

-- Four source rows assign the same car to two drivers on one date. Keep those
-- historical rows, while retaining strict uniqueness for every new app record.
alter table public.waha_assignment_history
    drop constraint if exists waha_assignment_history_car_id_date_key;

create unique index if not exists waha_assignment_history_current_car_date_key
    on public.waha_assignment_history (car_id, date)
    where legacy_import = false;

-- Some old Waha rows have blank used-by/destination snapshots. New records must
-- still provide both fields.
alter table public.waha_assignment_history
    drop constraint if exists waha_assignment_history_used_by_check;
alter table public.waha_assignment_history
    drop constraint if exists waha_assignment_history_destination_check;
alter table public.waha_assignment_history
    drop constraint if exists waha_assignment_history_required_details_check;
alter table public.waha_assignment_history
    add constraint waha_assignment_history_required_details_check check (
        legacy_import
        or (
            btrim(used_by) <> ''
            and btrim(destination) <> ''
        )
    );

-- The old rent history never stored destination. Legacy on-duty rows may retain
-- that missing value; all newly created on-duty rows still require complete data.
alter table public.rent_assignment_history
    drop constraint if exists rent_on_duty_fields_check;
alter table public.rent_assignment_history
    add constraint rent_on_duty_fields_check check (
        (
            duty_status = 'ON_DUTY'
            and duty_type is not null
            and (
                legacy_import
                or (
                    btrim(coalesce(used_by, '')) <> ''
                    and btrim(coalesce(destination, '')) <> ''
                )
            )
        )
        or
        (
            duty_status <> 'ON_DUTY'
            and duty_type is null
            and used_by is null
            and destination is null
        )
    );

commit;
