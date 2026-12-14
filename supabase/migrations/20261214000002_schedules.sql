-- Karachi Jobs : schedules
-- Run AFTER the fetch-jobs Edge Function is deployed.
-- Jooble: every 6 hours (about 32 of 100 daily requests).
-- JSearch: once a day, 2 requests (about 60 of 200 monthly requests).

create extension if not exists pg_cron;
create extension if not exists pg_net with schema extensions;

do $$ begin
  perform cron.unschedule(jobname) from cron.job
   where jobname in ('kj-fetch-jooble', 'kj-fetch-jsearch', 'kj-cleanup');
end $$;

select cron.schedule('kj-fetch-jooble', '5 */6 * * *', $$
  select net.http_post(
    url := 'https://gjmdgnqcqkytdjetbndm.supabase.co/functions/v1/fetch-jobs?source=jooble',
    headers := '{"Content-Type": "application/json"}'::jsonb,
    body := '{}'::jsonb,
    timeout_milliseconds := 60000);
$$);

select cron.schedule('kj-fetch-jsearch', '15 1 * * *', $$
  select net.http_post(
    url := 'https://gjmdgnqcqkytdjetbndm.supabase.co/functions/v1/fetch-jobs?source=jsearch',
    headers := '{"Content-Type": "application/json"}'::jsonb,
    body := '{}'::jsonb,
    timeout_milliseconds := 60000);
$$);

select cron.schedule('kj-cleanup', '30 22 * * *', $$ select public.cleanup_old_jobs(); $$);
