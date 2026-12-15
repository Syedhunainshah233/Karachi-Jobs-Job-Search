// Karachi Jobs : fetch-jobs Edge Function
// Pulls Karachi jobs from Jooble, JSearch (OpenWeb Ninja) and SkillzDunya into public.jobs.
// Called by pg_cron. The app never calls job APIs directly.
//
// Secrets (Supabase Dashboard > Edge Functions > Secrets):
//   JOOBLE_API_KEY, JSEARCH_API_KEY, SKILLZDUNYA_API_KEY
// SUPABASE_URL and SUPABASE_SERVICE_ROLE_KEY are provided automatically.

import { createClient } from "npm:@supabase/supabase-js@2";

// Server key: the legacy service role key, or the first of the new secret keys.
function serverKey(): string {
  const legacy = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  if (legacy) return legacy;
  try {
    const keys = JSON.parse(Deno.env.get("SUPABASE_SECRET_KEYS") ?? "{}");
    const first = Object.values(keys)[0];
    if (typeof first === "string") return first;
  } catch (_) { /* ignore */ }
  throw new Error("No server key available");
}

const supabase = createClient(Deno.env.get("SUPABASE_URL")!, serverKey(), {
  auth: { persistSession: false },
});

// Minimum gap between runs, so a stranger calling the URL can't burn the quota.
const MIN_GAP_HOURS: Record<string, number> = { jooble: 5, jsearch: 20, skillzdunya: 10 };
const SECRET: Record<string, string> = {
  jooble: "JOOBLE_API_KEY",
  jsearch: "JSEARCH_API_KEY",
  skillzdunya: "SKILLZDUNYA_API_KEY",
};

// Jooble: 100 requests/day. 8 per run x 4 runs = 32/day.
const JOOBLE_QUERIES = [
  { keywords: "jobs", page: 1 },
  { keywords: "jobs", page: 2 },
  { keywords: "jobs", page: 3 },
  { keywords: "sales marketing", page: 1 },
  { keywords: "software developer IT", page: 1 },
  { keywords: "accountant finance", page: 1 },
  { keywords: "customer service call center", page: 1 },
  { keywords: "teacher admin office", page: 1 },
];

// Rotates through these, 5 per day (~150 of 200 monthly requests)
const JSEARCH_ALL = [
  "jobs in Karachi, Pakistan",
  "sales jobs in Karachi",
  "software developer jobs in Karachi",
  "accountant jobs in Karachi",
  "customer service jobs in Karachi",
  "marketing jobs in Karachi",
  "admin office jobs in Karachi",
  "teacher jobs in Karachi",
  "engineer jobs in Karachi",
  "remote jobs Pakistan",
];
const day = Math.floor(Date.now() / 86400000);
const JSEARCH_QUERIES = Array.from({ length: 5 }, (_, i) => JSEARCH_ALL[(day * 5 + i) % JSEARCH_ALL.length]);

type JobRow = {
  title: string;
  company: string | null;
  city: string;
  description: string | null;
  source: string;
  apply_link: string | null;
  external_id: string;
  posted_at: string;
  salary: string | null;
  job_type: string | null;
  company_logo: string | null;
  dedupe_key: string;
  experience?: string | null;
  expires_at?: string | null;
};

const clean = (s: unknown, max = 6000): string | null => {
  if (typeof s !== "string") return null;
  const t = s
    .replace(/<br\s*\/?>/gi, "\n")
    .replace(/<[^>]+>/g, " ")
    .replace(/&nbsp;/g, " ")
    .replace(/&amp;/g, "&")
    .replace(/&quot;/g, '"')
    .replace(/&#39;/g, "'")
    .replace(/&lt;/g, "<")
    .replace(/&gt;/g, ">")
    .replace(/[ \t]+/g, " ")
    .replace(/\n\s*\n\s*\n+/g, "\n\n")
    .trim();
  return t ? t.slice(0, max) : null;
};

const dedupeKey = (title: string, company: string | null) =>
  `${title}|${company ?? ""}`.toLowerCase().replace(/[^a-z0-9|]/g, "");

const validDate = (s: unknown): string => {
  const d = typeof s === "string" ? new Date(s) : null;
  return d && !isNaN(d.getTime()) && d.getTime() <= Date.now() + 86400000
    ? d.toISOString()
    : new Date().toISOString();
};

const normType = (s: unknown): string | null => {
  if (typeof s !== "string" || !s) return null;
  const t = s.toLowerCase();
  if (t.includes("full")) return "Full-time";
  if (t.includes("part")) return "Part-time";
  if (t.includes("intern")) return "Internship";
  if (t.includes("contract") || t.includes("temporary")) return "Contract";
  return null;
};

// Short log of what each API call returned, saved in fetch_runs.note
let trace: string[] = [];

async function fetchJooble(key: string): Promise<JobRow[]> {
  const rows: JobRow[] = [];
  for (const q of JOOBLE_QUERIES) {
    const res = await fetch(`https://jooble.org/api/${key}`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ keywords: q.keywords, location: "Karachi, Pakistan", page: String(q.page) }),
    });
    if (!res.ok) {
      const body = await res.text();
      console.error("jooble", res.status, body);
      trace.push(`jooble ${res.status} ${body.slice(0, 60)}`);
      continue;
    }
    const data = await res.json();
    const list = Array.isArray(data?.jobs) ? data.jobs : [];
    trace.push(`jooble ok ${list.length}/${data?.totalCount ?? "?"}`);
    for (const j of list) {
      const loc = String(j.location ?? "");
      if (loc && !/karachi/i.test(loc)) continue;
      const title = clean(j.title, 200);
      if (!title || !j.id) continue;
      const company = clean(j.company, 200);
      rows.push({
        title,
        company,
        city: "Karachi",
        description: clean(j.snippet),
        source: "Jooble",
        apply_link: typeof j.link === "string" ? j.link : null,
        external_id: `jooble:${j.id}`,
        posted_at: validDate(j.updated),
        salary: clean(j.salary, 100),
        job_type: normType(j.type),
        company_logo: null,
        dedupe_key: dedupeKey(title, company),
      });
    }
  }
  return rows;
}

async function fetchJSearch(key: string): Promise<JobRow[]> {
  const rows: JobRow[] = [];
  for (const query of JSEARCH_QUERIES) {
    const url = new URL("https://api.openwebninja.com/jsearch/search-v2");
    url.searchParams.set("query", query);
    url.searchParams.set("country", "pk");
    url.searchParams.set("date_posted", "week");
    const res = await fetch(url, { headers: { "x-api-key": key } });
    if (!res.ok) {
      const body = await res.text();
      console.error("jsearch", res.status, body);
      trace.push(`jsearch ${res.status} ${body.slice(0, 60)}`);
      continue;
    }
    const data = await res.json();
    // search-v2 may return data as a list or as { jobs: [...] }
    const d = data?.data;
    const list = Array.isArray(d) ? d : Array.isArray(d?.jobs) ? d.jobs : Array.isArray(data?.jobs) ? data.jobs : [];
    trace.push(`jsearch ok ${list.length}`);
    for (const j of list) {
      const city = String(j.job_city ?? j.job_location ?? "");
      if (city && !/karachi/i.test(city) && !j.job_is_remote) continue;
      if (!city && !/karachi/i.test(String(j.job_description ?? "")) && !j.job_is_remote) continue;
      const title = clean(j.job_title, 200);
      if (!title || !j.job_id) continue;
      const company = clean(j.employer_name, 200);
      rows.push({
        title,
        company,
        city: "Karachi",
        description: clean(j.job_description),
        source: j.job_publisher ? `${clean(j.job_publisher, 60)}` : "JSearch",
        apply_link: typeof j.job_apply_link === "string" ? j.job_apply_link : null,
        external_id: `jsearch:${j.job_id}`,
        posted_at: validDate(j.job_posted_at_datetime_utc),
        salary: clean(j.job_salary_string, 100),
        job_type: normType(j.job_employment_type) ?? (j.job_is_remote ? "Remote" : null),
        company_logo: typeof j.employer_logo === "string" ? j.employer_logo : null,
        dedupe_key: dedupeKey(title, company),
      });
    }
  }
  return rows;
}

// SkillzDunya: free, 60 requests/minute. Up to 5 pages of 100 open Karachi jobs per run.
// Their licence: each job must link to its source_url (the SkillzDunya job page),
// so apply_link is that page and the app shows "Source: SkillzDunya" as a link.
async function fetchSkillzDunya(key: string): Promise<JobRow[]> {
  const rows: JobRow[] = [];
  for (let page = 1; page <= 5; page++) {
    const url = new URL("https://skillzdunya.com/api/v1/jobs");
    url.searchParams.set("city", "karachi");
    url.searchParams.set("status", "open");
    url.searchParams.set("sort", "newest");
    url.searchParams.set("per_page", "100");
    url.searchParams.set("page", String(page));
    const res = await fetch(url, { headers: { "X-Api-Key": key, Accept: "application/json" } });
    if (!res.ok) {
      const body = await res.text();
      console.error("skillzdunya", res.status, body);
      trace.push(`skillzdunya ${res.status} ${body.slice(0, 60)}`);
      break;
    }
    const data = await res.json();
    const list = Array.isArray(data?.data) ? data.data : [];
    trace.push(`skillzdunya p${page} ${list.length}/${data?.meta?.total ?? "?"}`);
    for (const j of list) {
      if (j.is_expired) continue;
      const title = clean(j.title, 200);
      const link = typeof j.source_url === "string" ? j.source_url : typeof j.url === "string" ? j.url : null;
      if (!title || !link || j.id == null) continue;
      const org = j.organization;
      const company = clean(typeof org === "string" ? org : org?.title ?? org?.name, 200);
      const text = (v: unknown) => (Array.isArray(v) ? v.map((x) => (typeof x === "string" ? x : x?.title ?? x?.name)).filter(Boolean).join(", ") : clean(v, 300));
      const parts = [
        j.total_vacancies ? `Vacancies: ${j.total_vacancies}` : null,
        text(j.education_required) ? `Education: ${text(j.education_required)}` : null,
        text(j.qualifications) ? `Qualifications: ${text(j.qualifications)}` : null,
        text(j.experience_required) ? `Experience: ${text(j.experience_required)}` : null,
        text(j.age_limit) ? `Age limit: ${text(j.age_limit)}` : null,
        text(j.gender) ? `Gender: ${text(j.gender)}` : null,
        j.deadline ? `Last date to apply: ${String(j.deadline).slice(0, 10)}` : null,
        j.is_government ? "Government job." : null,
        "Full details and the original advertisement are on SkillzDunya.",
      ].filter(Boolean);
      const deadline = typeof j.deadline === "string" ? new Date(`${j.deadline.slice(0, 10)}T23:59:59+05:00`) : null;
      rows.push({
        title,
        company,
        city: "Karachi",
        description: parts.join("\n"),
        source: "SkillzDunya",
        apply_link: link,
        external_id: `skillzdunya:${j.id}`,
        posted_at: validDate(j.published_at),
        salary: clean(j.salary_range, 100),
        job_type: j.is_government ? "Government" : null,
        company_logo: null,
        dedupe_key: dedupeKey(title, company),
        experience: clean(j.experience_required, 60),
        expires_at: deadline && !isNaN(deadline.getTime()) ? deadline.toISOString() : null,
      });
    }
    if (!data?.links?.next || list.length < 100) break;
  }
  return rows;
}

async function store(rows: JobRow[]): Promise<number> {
  // Every row carries the same columns, so the bulk insert never mixes shapes
  rows = rows.map((r) => ({ experience: null, expires_at: null, ...r }));
  // Dedupe inside the batch
  const seen = new Set<string>();
  rows = rows.filter((r) => !seen.has(r.dedupe_key) && seen.add(r.dedupe_key));
  if (!rows.length) return 0;

  // Dedupe against what's already stored (same title + company from any source)
  const existing = new Set<string>();
  for (let i = 0; i < rows.length; i += 100) {
    const keys = rows.slice(i, i + 100).map((r) => r.dedupe_key);
    const { data, error } = await supabase.from("jobs").select("dedupe_key").in("dedupe_key", keys);
    if (error) throw error;
    data?.forEach((d) => existing.add(d.dedupe_key));
  }
  const fresh = rows.filter((r) => !existing.has(r.dedupe_key));
  if (!fresh.length) return 0;

  const { data, error } = await supabase
    .from("jobs")
    .upsert(fresh, { onConflict: "external_id", ignoreDuplicates: true })
    .select("id");
  if (error) throw error;
  return data?.length ?? 0;
}

Deno.serve(async (req) => {
  const source = new URL(req.url).searchParams.get("source") ?? "";
  if (!(source in MIN_GAP_HOURS)) {
    return Response.json({ error: "source must be jooble, jsearch or skillzdunya" }, { status: 400 });
  }

  trace = [];
  const { data: last, error: lastError } = await supabase.from("fetch_runs").select("last_run")
    .eq("source", source).maybeSingle();
  if (lastError) {
    return Response.json({ error: `database: ${lastError.message}` }, { status: 500 });
  }
  if (last && Date.now() - new Date(last.last_run).getTime() < MIN_GAP_HOURS[source] * 3600_000) {
    return Response.json({ skipped: true, reason: "ran recently" });
  }
  await supabase.from("fetch_runs").upsert({ source, last_run: new Date().toISOString() });

  try {
    const key = Deno.env.get(SECRET[source]);
    if (!key) throw new Error(`Missing secret for ${source}`);
    trace = [];
    const rows = source === "jooble" ? await fetchJooble(key)
      : source === "jsearch" ? await fetchJSearch(key)
      : await fetchSkillzDunya(key);
    const inserted = await store(rows);
    await supabase.from("fetch_runs").upsert({
      source, last_run: new Date().toISOString(), inserted,
      note: `fetched ${rows.length}; ${trace.join(" | ")}`.slice(0, 500),
    });
    return Response.json({ source, fetched: rows.length, inserted, trace });
  } catch (e) {
    console.error(e);
    await supabase.from("fetch_runs").upsert({
      source, last_run: new Date().toISOString(), inserted: 0, note: String(e).slice(0, 300),
    });
    return Response.json({ error: String(e) }, { status: 500 });
  }
});
