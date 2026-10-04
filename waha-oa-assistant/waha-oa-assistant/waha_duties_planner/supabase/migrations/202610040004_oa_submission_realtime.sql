-- Enable Supabase Postgres Changes for the submission request queue.
-- Realtime events are wake-up signals; workers always claim rows in Postgres.
do $$
begin
    if not exists (select 1 from pg_publication where pubname = 'supabase_realtime') then
        create publication supabase_realtime;
    end if;
    if not exists (
        select 1 from pg_publication_tables
        where pubname = 'supabase_realtime'
          and schemaname = 'public'
          and tablename = 'oa_submission_requests'
    ) then
        alter publication supabase_realtime add table public.oa_submission_requests;
    end if;
end;
$$;
