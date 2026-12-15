-- Karachi Jobs : full setup in one go. Paste ALL of this in Supabase > SQL Editor and press Run.

-- Karachi Jobs : app schema
-- Run this whole file once in Supabase Dashboard > SQL Editor.
-- Safe to run again: everything uses "if not exists" / "or replace".

------------------------------------------------------------
-- 1. Profiles (job seekers and companies)
------------------------------------------------------------
create table if not exists public.profiles (
  id             uuid primary key references auth.users(id) on delete cascade,
  role           text check (role in ('job_seeker', 'company')),
  email          text,
  full_name      text,
  phone          text,
  city           text default 'Karachi',
  field          text,
  experience     text,
  cv_path        text,
  cv_name        text,
  company_name   text,
  contact_person text,
  website        text,
  address        text,
  logo_url       text,
  is_admin       boolean not null default false,
  created_at     timestamptz not null default now(),
  updated_at     timestamptz not null default now()
);
alter table public.profiles enable row level security;

-- Helper functions (security definer so policies don't recurse)
create or replace function public.is_admin() returns boolean
language sql stable security definer set search_path = '' as $$
  select coalesce((select p.is_admin from public.profiles p where p.id = auth.uid()), false);
$$;

create or replace function public.my_role() returns text
language sql stable security definer set search_path = '' as $$
  select p.role from public.profiles p where p.id = auth.uid();
$$;

-- New user -> profile row (registration details arrive as user metadata)
create or replace function public.handle_new_user() returns trigger
language plpgsql security definer set search_path = '' as $$
declare m jsonb := coalesce(new.raw_user_meta_data, '{}'::jsonb);
begin
  insert into public.profiles (id, email, role, full_name, phone, city, field, experience,
                               company_name, contact_person, website, address)
  values (new.id, new.email,
          case when m->>'role' in ('job_seeker', 'company') then m->>'role' end,
          coalesce(m->>'full_name', m->>'name'),
          m->>'phone',
          coalesce(nullif(m->>'city', ''), 'Karachi'),
          m->>'field', m->>'experience',
          m->>'company_name', m->>'contact_person', m->>'website', m->>'address')
  on conflict (id) do nothing;
  return new;
end $$;

drop trigger if exists on_auth_user_created on auth.users;
create trigger on_auth_user_created after insert on auth.users
  for each row execute function public.handle_new_user();

-- Users who signed up before this migration
insert into public.profiles (id, email, full_name)
select u.id, u.email, coalesce(u.raw_user_meta_data->>'full_name', u.raw_user_meta_data->>'name')
from auth.users u on conflict (id) do nothing;

-- Role can be chosen once, never switched later
create or replace function public.guard_profile_update() returns trigger
language plpgsql as $$
begin
  if old.role is not null and new.role is distinct from old.role then
    raise exception 'Role cannot be changed';
  end if;
  new.updated_at := now();
  return new;
end $$;
drop trigger if exists profiles_guard on public.profiles;
create trigger profiles_guard before update on public.profiles
  for each row execute function public.guard_profile_update();

------------------------------------------------------------
-- 2. Jobs (existing table, extended for company posts + reports)
------------------------------------------------------------
alter table public.jobs
  add column if not exists company_id    uuid references public.profiles(id) on delete cascade,
  add column if not exists company_logo  text,
  add column if not exists salary        text,
  add column if not exists job_type      text,
  add column if not exists experience    text,
  add column if not exists contact_email text,
  add column if not exists dedupe_key    text,
  add column if not exists status        text not null default 'active',
  add column if not exists report_count  integer not null default 0,
  add column if not exists expires_at    timestamptz;

do $$ begin
  alter table public.jobs add constraint jobs_status_check
    check (status in ('active', 'under_review', 'rejected'));
exception when duplicate_object then null; end $$;

alter table public.jobs alter column apply_link drop not null;
alter table public.jobs alter column posted_at set default now();

create index if not exists jobs_feed_idx    on public.jobs (status, posted_at desc);
create index if not exists jobs_company_idx on public.jobs (company_id);
create index if not exists jobs_dedupe_idx  on public.jobs (dedupe_key);

-- Company posts: fill trusted values server side
create or replace function public.prepare_company_job() returns trigger
language plpgsql security definer set search_path = '' as $$
declare p public.profiles;
begin
  if new.company_id is null then return new; end if;
  select * into p from public.profiles where id = new.company_id;
  if tg_op = 'INSERT' then
    new.source       := 'company';
    new.status       := 'active';
    new.report_count := 0;
    new.posted_at    := now();
    new.expires_at   := now() + interval '30 days';
    new.external_id  := null;
  end if;
  new.company      := coalesce(nullif(p.company_name, ''), new.company);
  new.company_logo := p.logo_url;
  return new;
end $$;
drop trigger if exists jobs_prepare_company on public.jobs;
create trigger jobs_prepare_company before insert or update on public.jobs
  for each row execute function public.prepare_company_job();

-- Replace old policies with the new set
do $$ declare p record; begin
  for p in select policyname from pg_policies where schemaname = 'public' and tablename = 'jobs' loop
    execute format('drop policy %I on public.jobs', p.policyname);
  end loop;
end $$;

create policy jobs_public_read on public.jobs for select to anon, authenticated
  using (status = 'active' and (expires_at is null or expires_at > now()));
create policy jobs_owner_read on public.jobs for select to authenticated
  using (company_id = auth.uid());
create policy jobs_admin_read on public.jobs for select to authenticated
  using (public.is_admin());
create policy jobs_company_insert on public.jobs for insert to authenticated
  with check (company_id = auth.uid() and public.my_role() = 'company');
create policy jobs_company_update on public.jobs for update to authenticated
  using (company_id = auth.uid()) with check (company_id = auth.uid());
create policy jobs_company_delete on public.jobs for delete to authenticated
  using (company_id = auth.uid());

grant select on public.jobs to anon, authenticated;
grant insert (title, company, city, description, salary, job_type, experience,
              contact_email, apply_link, company_id) on public.jobs to authenticated;
grant update (title, city, description, salary, job_type, experience,
              contact_email, apply_link) on public.jobs to authenticated;
grant delete on public.jobs to authenticated;

do $$ declare s text := pg_get_serial_sequence('public.jobs', 'id'); begin
  if s is not null then execute format('grant usage on sequence %s to authenticated', s); end if;
end $$;

------------------------------------------------------------
-- 3. Applications
------------------------------------------------------------
create table if not exists public.applications (
  id          bigint generated always as identity primary key,
  job_id      bigint not null references public.jobs(id) on delete cascade,
  user_id     uuid not null default auth.uid() references public.profiles(id) on delete cascade,
  kind        text not null default 'in_app' check (kind in ('in_app', 'external')),
  cover_note  text check (char_length(cover_note) <= 1000),
  cv_path     text,
  status      text not null default 'sent' check (status in ('sent', 'viewed', 'shortlisted', 'rejected')),
  created_at  timestamptz not null default now(),
  unique (job_id, user_id)
);
alter table public.applications enable row level security;
create index if not exists applications_user_idx on public.applications (user_id, created_at desc);

create or replace function public.owns_job(p_job bigint) returns boolean
language sql stable security definer set search_path = '' as $$
  select exists (select 1 from public.jobs j where j.id = p_job and j.company_id = auth.uid());
$$;

drop policy if exists applications_own_read on public.applications;
drop policy if exists applications_company_read on public.applications;
drop policy if exists applications_own_insert on public.applications;
drop policy if exists applications_own_delete on public.applications;
drop policy if exists applications_company_update on public.applications;
create policy applications_own_read on public.applications for select to authenticated
  using (user_id = auth.uid());
create policy applications_company_read on public.applications for select to authenticated
  using (kind = 'in_app' and public.owns_job(job_id));
create policy applications_own_insert on public.applications for insert to authenticated
  with check (user_id = auth.uid() and public.my_role() = 'job_seeker');
create policy applications_own_delete on public.applications for delete to authenticated
  using (user_id = auth.uid());
create policy applications_company_update on public.applications for update to authenticated
  using (public.owns_job(job_id)) with check (public.owns_job(job_id));

grant select, delete on public.applications to authenticated;
grant insert (job_id, kind, cover_note, cv_path) on public.applications to authenticated;
grant update (status) on public.applications to authenticated;

-- Companies can read the profiles of people who applied to their jobs
create or replace function public.is_my_applicant(p_user uuid) returns boolean
language sql stable security definer set search_path = '' as $$
  select exists (select 1 from public.applications a join public.jobs j on j.id = a.job_id
                 where a.user_id = p_user and a.kind = 'in_app' and j.company_id = auth.uid());
$$;

drop policy if exists profiles_own_read on public.profiles;
drop policy if exists profiles_applicant_read on public.profiles;
drop policy if exists profiles_own_update on public.profiles;
create policy profiles_own_read on public.profiles for select to authenticated
  using (id = auth.uid());
create policy profiles_applicant_read on public.profiles for select to authenticated
  using (public.is_my_applicant(id));
create policy profiles_own_update on public.profiles for update to authenticated
  using (id = auth.uid()) with check (id = auth.uid());

grant select on public.profiles to authenticated;
grant update (role, full_name, phone, city, field, experience, cv_path, cv_name,
              company_name, contact_person, website, address, logo_url) on public.profiles to authenticated;

------------------------------------------------------------
-- 4. Saved jobs
------------------------------------------------------------
create table if not exists public.saved_jobs (
  user_id    uuid not null default auth.uid() references public.profiles(id) on delete cascade,
  job_id     bigint not null references public.jobs(id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key (user_id, job_id)
);
alter table public.saved_jobs enable row level security;
drop policy if exists saved_own on public.saved_jobs;
create policy saved_own on public.saved_jobs for all to authenticated
  using (user_id = auth.uid()) with check (user_id = auth.uid());
grant select, delete on public.saved_jobs to authenticated;
grant insert (job_id) on public.saved_jobs to authenticated;

------------------------------------------------------------
-- 5. Reports (5 reports -> admin review)
------------------------------------------------------------
create table if not exists public.reports (
  id          bigint generated always as identity primary key,
  job_id      bigint not null references public.jobs(id) on delete cascade,
  reporter_id uuid not null default auth.uid() references public.profiles(id) on delete cascade,
  reason      text not null check (char_length(reason) <= 100),
  details     text check (char_length(details) <= 500),
  created_at  timestamptz not null default now(),
  unique (job_id, reporter_id)
);
alter table public.reports enable row level security;
drop policy if exists reports_own_insert on public.reports;
drop policy if exists reports_own_read on public.reports;
drop policy if exists reports_admin_read on public.reports;
create policy reports_own_insert on public.reports for insert to authenticated
  with check (reporter_id = auth.uid());
create policy reports_own_read on public.reports for select to authenticated
  using (reporter_id = auth.uid());
create policy reports_admin_read on public.reports for select to authenticated
  using (public.is_admin());
grant select on public.reports to authenticated;
grant insert (job_id, reason, details) on public.reports to authenticated;

create or replace function public.on_report_added() returns trigger
language plpgsql security definer set search_path = '' as $$
declare n int;
begin
  select count(*) into n from public.reports where job_id = new.job_id;
  update public.jobs
     set report_count = n,
         status = case when n >= 5 and status = 'active' then 'under_review' else status end
   where id = new.job_id;
  return new;
end $$;
drop trigger if exists reports_count on public.reports;
create trigger reports_count after insert on public.reports
  for each row execute function public.on_report_added();

-- Admin: approve (back to active, reports cleared) or reject
create or replace function public.admin_review_job(p_job bigint, p_approve boolean) returns void
language plpgsql security definer set search_path = '' as $$
begin
  if not public.is_admin() then raise exception 'Admins only'; end if;
  if p_approve then
    delete from public.reports where job_id = p_job;
    update public.jobs set status = 'active', report_count = 0 where id = p_job;
  else
    update public.jobs set status = 'rejected' where id = p_job;
  end if;
end $$;
revoke execute on function public.admin_review_job(bigint, boolean) from public, anon;
grant execute on function public.admin_review_job(bigint, boolean) to authenticated;

------------------------------------------------------------
-- 6. Delete my account (Play Store requirement)
------------------------------------------------------------
create or replace function public.delete_my_account() returns void
language plpgsql security definer set search_path = '' as $$
begin
  if auth.uid() is null then raise exception 'Not signed in'; end if;
  delete from auth.users where id = auth.uid();
end $$;
revoke execute on function public.delete_my_account() from public, anon;
grant execute on function public.delete_my_account() to authenticated;

------------------------------------------------------------
-- 7. Storage: CVs (private) and company logos (public), max 2 MB
------------------------------------------------------------
insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types) values
  ('cvs', 'cvs', false, 2097152, array[
     'application/pdf', 'application/msword',
     'application/vnd.openxmlformats-officedocument.wordprocessingml.document',
     'image/png', 'image/jpeg']),
  ('logos', 'logos', true, 2097152, array['image/png', 'image/jpeg', 'image/webp'])
on conflict (id) do update set public = excluded.public,
  file_size_limit = excluded.file_size_limit, allowed_mime_types = excluded.allowed_mime_types;

create or replace function public.can_view_cv(p_name text) returns boolean
language sql stable security definer set search_path = '' as $$
  select exists (select 1 from public.applications a join public.jobs j on j.id = a.job_id
                 where j.company_id = auth.uid() and a.kind = 'in_app'
                   and a.user_id::text = split_part(p_name, '/', 1));
$$;

drop policy if exists "cvs own read" on storage.objects;
drop policy if exists "cvs company read" on storage.objects;
drop policy if exists "cvs own insert" on storage.objects;
drop policy if exists "cvs own update" on storage.objects;
drop policy if exists "cvs own delete" on storage.objects;
drop policy if exists "logos own insert" on storage.objects;
drop policy if exists "logos own update" on storage.objects;
drop policy if exists "logos own delete" on storage.objects;
drop policy if exists "logos own read" on storage.objects;

create policy "cvs own read" on storage.objects for select to authenticated
  using (bucket_id = 'cvs' and split_part(name, '/', 1) = auth.uid()::text);
create policy "cvs company read" on storage.objects for select to authenticated
  using (bucket_id = 'cvs' and public.can_view_cv(name));
create policy "cvs own insert" on storage.objects for insert to authenticated
  with check (bucket_id = 'cvs' and split_part(name, '/', 1) = auth.uid()::text);
create policy "cvs own update" on storage.objects for update to authenticated
  using (bucket_id = 'cvs' and split_part(name, '/', 1) = auth.uid()::text);
create policy "cvs own delete" on storage.objects for delete to authenticated
  using (bucket_id = 'cvs' and split_part(name, '/', 1) = auth.uid()::text);

create policy "logos own read" on storage.objects for select to authenticated
  using (bucket_id = 'logos' and split_part(name, '/', 1) = auth.uid()::text);
create policy "logos own insert" on storage.objects for insert to authenticated
  with check (bucket_id = 'logos' and split_part(name, '/', 1) = auth.uid()::text);
create policy "logos own update" on storage.objects for update to authenticated
  using (bucket_id = 'logos' and split_part(name, '/', 1) = auth.uid()::text);
create policy "logos own delete" on storage.objects for delete to authenticated
  using (bucket_id = 'logos' and split_part(name, '/', 1) = auth.uid()::text);

------------------------------------------------------------
-- 8. Job fetcher bookkeeping + cleanup
------------------------------------------------------------
create table if not exists public.fetch_runs (
  source   text primary key,
  last_run timestamptz not null,
  inserted integer not null default 0,
  note     text
);
alter table public.fetch_runs enable row level security;  -- no policies: service role only

create or replace function public.cleanup_old_jobs() returns void
language sql security definer set search_path = '' as $$
  delete from public.jobs
   where (company_id is null and posted_at < now() - interval '30 days')
      or (company_id is not null and expires_at < now() - interval '7 days')
      or (status = 'rejected' and posted_at < now() - interval '7 days');
$$;
revoke execute on function public.cleanup_old_jobs() from public, anon, authenticated;

------------------------------------------------------------
-- 9. Server (service_role) access. New tables get no grants automatically in this project.
------------------------------------------------------------
grant usage on schema public to service_role;
grant all on all tables in schema public to service_role;
grant all on all sequences in schema public to service_role;
grant execute on all functions in schema public to service_role;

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
-- Karachi Jobs : each company can have at most 3 active jobs at a time.
-- Active = not rejected and not expired. Deleting or expiry frees a slot.

create or replace function public.limit_company_jobs() returns trigger
language plpgsql security definer set search_path = '' as $$
declare n int;
begin
  if new.company_id is null then return new; end if;
  select count(*) into n from public.jobs
   where company_id = new.company_id
     and status <> 'rejected'
     and (expires_at is null or expires_at > now());
  if n >= 3 then
    raise exception 'JOB_LIMIT: You can have at most 3 active jobs. Delete an old job to post a new one.';
  end if;
  return new;
end $$;

drop trigger if exists jobs_limit_company on public.jobs;
create trigger jobs_limit_company before insert on public.jobs
  for each row execute function public.limit_company_jobs();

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
