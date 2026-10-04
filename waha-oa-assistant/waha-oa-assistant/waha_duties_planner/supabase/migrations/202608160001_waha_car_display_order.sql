-- Persist the Waha car order across every planner device.
alter table public.waha_cars
    add column if not exists display_order integer not null default 0;

with ordered as (
    select id, row_number() over (order by plate_number, id) - 1 as position
    from public.waha_cars
)
update public.waha_cars as car
set display_order = ordered.position
from ordered
where car.id = ordered.id
  and not exists (
      select 1
      from public.waha_cars existing
      where existing.display_order <> 0
  );

create index if not exists waha_cars_display_order_idx
    on public.waha_cars(display_order, plate_number);
