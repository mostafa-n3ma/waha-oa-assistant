-- Delete exactly one calendar month of plan history in a single transaction.
-- The strict first-day parameter prevents an unbounded or partial-table delete.

create or replace function public.delete_history_month(
    p_month_start date
)
returns void
language plpgsql
security invoker
set search_path = ''
as $$
declare
    v_month_end_exclusive date;
begin
    if p_month_start is null or p_month_start <> date_trunc('month', p_month_start)::date then
        raise exception 'The history month must start on the first day of a calendar month.';
    end if;

    v_month_end_exclusive := (p_month_start + interval '1 month')::date;

    delete from public.waha_assignment_history
    where date >= p_month_start and date < v_month_end_exclusive;

    delete from public.rent_assignment_history
    where date >= p_month_start and date < v_month_end_exclusive;
end;
$$;

revoke all on function public.delete_history_month(date) from public;
grant execute on function public.delete_history_month(date) to authenticated;

notify pgrst, 'reload schema';
