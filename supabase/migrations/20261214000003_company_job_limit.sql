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
