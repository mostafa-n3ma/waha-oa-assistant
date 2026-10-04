-- Persist Waha and rent driver ordering across every planner device.
alter table public.waha_drivers
    add column if not exists display_order integer not null default 0;

alter table public.rent_drivers
    add column if not exists display_order integer not null default 0;

with ordered as (
    select id, row_number() over (order by english_name, id) - 1 as position
    from public.waha_drivers
)
update public.waha_drivers as driver
set display_order = ordered.position
from ordered
where driver.id = ordered.id
  and not exists (
      select 1
      from public.waha_drivers existing
      where existing.display_order <> 0
  );

with ordered as (
    select id, row_number() over (order by english_name, id) - 1 as position
    from public.rent_drivers
)
update public.rent_drivers as driver
set display_order = ordered.position
from ordered
where driver.id = ordered.id
  and not exists (
      select 1
      from public.rent_drivers existing
      where existing.display_order <> 0
  );

create index if not exists waha_drivers_display_order_idx
    on public.waha_drivers(display_order, english_name);

create index if not exists rent_drivers_display_order_idx
    on public.rent_drivers(display_order, english_name);

-- Make the new columns immediately visible to the Supabase REST API.
notify pgrst, 'reload schema';
