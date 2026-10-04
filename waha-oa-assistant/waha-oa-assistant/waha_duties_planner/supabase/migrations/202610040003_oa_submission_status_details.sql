-- Adds requester and worker labels to an existing OA submission queue.
alter table public.oa_submission_requests
    add column if not exists requested_by text;
alter table public.oa_submission_requests
    add column if not exists claimed_by text;

update public.oa_submission_requests
set requested_by = 'Earlier app'
where requested_by is null or btrim(requested_by) = '';

alter table public.oa_submission_requests
    alter column requested_by set not null;
alter table public.oa_submission_requests
    add constraint oa_submission_requested_by_nonempty check (btrim(requested_by) <> '');

drop function if exists public.claim_next_oa_submission();

create function public.claim_next_oa_submission(p_worker_name text)
returns setof public.oa_submission_requests
language sql security invoker set search_path = '' as $$
    update public.oa_submission_requests
    set status = 'running', claimed_at = now(),
        claimed_by = coalesce(nullif(left(btrim(p_worker_name), 80), ''), 'Windows Signed Forms')
    where id = (
        select id from public.oa_submission_requests
        where owner_id = auth.uid() and status = 'queued'
        order by requested_at, id
        for update skip locked
        limit 1
    )
    returning *;
$$;

revoke all on function public.claim_next_oa_submission(text) from public;
grant execute on function public.claim_next_oa_submission(text) to authenticated;
