-- Karachi Jobs : SkillzDunya schedule
-- Fetches open Karachi jobs from the SkillzDunya Jobs API twice a day (08:20 and 20:20 Karachi time).
-- Needs the Edge Function secret SKILLZDUNYA_API_KEY.
-- The deployed function's slug is smooth-handler; change the URL if yours is fetch-jobs.

do $$ begin
  perform cron.unschedule(jobname) from cron.job where jobname = 'kj-fetch-skillzdunya';
end $$;

select cron.schedule('kj-fetch-skillzdunya', '20 3,15 * * *', $$
  select net.http_post(
    url := 'https://gjmdgnqcqkytdjetbndm.supabase.co/functions/v1/smooth-handler?source=skillzdunya',
    headers := '{"Content-Type": "application/json"}'::jsonb,
    body := '{}'::jsonb,
    timeout_milliseconds := 60000);
$$);
