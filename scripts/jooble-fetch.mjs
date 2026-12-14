// Karachi Jobs : Jooble fetcher (runs in GitHub Actions, because Jooble blocks Supabase servers).
// Needs env: JOOBLE_API_KEY, SUPABASE_URL, SUPABASE_SECRET_KEY
// Jooble limit: 100 requests/day. This uses 8 per run, 4 runs/day = 32.

const { JOOBLE_API_KEY, SUPABASE_URL, SUPABASE_SECRET_KEY } = process.env;
if (!JOOBLE_API_KEY || !SUPABASE_URL || !SUPABASE_SECRET_KEY) {
  console.error("Missing JOOBLE_API_KEY, SUPABASE_URL or SUPABASE_SECRET_KEY");
  process.exit(1);
}

const QUERIES = [
  { keywords: "", page: 1 },
  { keywords: "", page: 2 },
  { keywords: "", page: 3 },
  { keywords: "sales marketing", page: 1 },
  { keywords: "software developer IT", page: 1 },
  { keywords: "accountant finance", page: 1 },
  { keywords: "customer service call center", page: 1 },
  { keywords: "teacher admin office", page: 1 },
];

const clean = (s, max = 6000) => {
  if (typeof s !== "string") return null;
  const t = s.replace(/<br\s*\/?>/gi, "\n").replace(/<[^>]+>/g, " ")
    .replace(/&nbsp;/g, " ").replace(/&amp;/g, "&").replace(/&quot;/g, '"').replace(/&#39;/g, "'")
    .replace(/&lt;/g, "<").replace(/&gt;/g, ">").replace(/[ \t]+/g, " ").replace(/\n\s*\n\s*\n+/g, "\n\n").trim();
  return t ? t.slice(0, max) : null;
};
const dedupeKey = (title, company) => `${title}|${company ?? ""}`.toLowerCase().replace(/[^a-z0-9|]/g, "");
const validDate = (s) => {
  const d = typeof s === "string" ? new Date(s) : null;
  return d && !isNaN(d.getTime()) && d.getTime() <= Date.now() + 86400000 ? d.toISOString() : new Date().toISOString();
};
const normType = (s) => {
  if (typeof s !== "string" || !s) return null;
  const t = s.toLowerCase();
  if (t.includes("full")) return "Full-time";
  if (t.includes("part")) return "Part-time";
  if (t.includes("intern")) return "Internship";
  if (t.includes("contract") || t.includes("temporary")) return "Contract";
  return null;
};

const db = (path, init = {}) => fetch(`${SUPABASE_URL}/rest/v1/${path}`, {
  ...init,
  headers: { apikey: SUPABASE_SECRET_KEY, "Content-Type": "application/json", ...(init.headers ?? {}) },
});

const trace = [];
let rows = [];
for (const q of QUERIES) {
  const res = await fetch(`https://jooble.org/api/${JOOBLE_API_KEY}`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ keywords: q.keywords, location: "Karachi", page: String(q.page) }),
  });
  if (!res.ok) {
    trace.push(`${res.status}`);
    console.error("jooble", res.status, (await res.text()).slice(0, 200));
    continue;
  }
  const data = await res.json();
  const list = Array.isArray(data?.jobs) ? data.jobs : [];
  trace.push(`ok ${list.length}/${data?.totalCount ?? "?"}`);
  for (const j of list) {
    const loc = String(j.location ?? "");
    if (loc && !/karachi/i.test(loc)) continue;
    const title = clean(j.title, 200);
    if (!title || !j.id) continue;
    const company = clean(j.company, 200);
    rows.push({
      title, company, city: "Karachi", description: clean(j.snippet), source: "Jooble",
      apply_link: typeof j.link === "string" ? j.link : null,
      external_id: `jooble:${j.id}`, posted_at: validDate(j.updated),
      salary: clean(j.salary, 100), job_type: normType(j.type), company_logo: null,
      dedupe_key: dedupeKey(title, company),
    });
  }
}
console.log("jooble:", trace.join(" | "));

const seen = new Set();
rows = rows.filter((r) => !seen.has(r.dedupe_key) && seen.add(r.dedupe_key));

const existing = new Set();
for (let i = 0; i < rows.length; i += 50) {
  const keys = rows.slice(i, i + 50).map((r) => `"${r.dedupe_key}"`).join(",");
  const res = await db(`jobs?select=dedupe_key&dedupe_key=in.(${encodeURIComponent(keys)})`);
  if (!res.ok) throw new Error(`supabase read ${res.status}: ${await res.text()}`);
  (await res.json()).forEach((d) => existing.add(d.dedupe_key));
}
const fresh = rows.filter((r) => !existing.has(r.dedupe_key));

let inserted = 0;
if (fresh.length) {
  const res = await db("jobs?on_conflict=external_id", {
    method: "POST",
    headers: { Prefer: "resolution=ignore-duplicates,return=representation" },
    body: JSON.stringify(fresh),
  });
  if (!res.ok) throw new Error(`supabase insert ${res.status}: ${await res.text()}`);
  inserted = (await res.json()).length;
}

await db("fetch_runs?on_conflict=source", {
  method: "POST",
  headers: { Prefer: "resolution=merge-duplicates" },
  body: JSON.stringify({
    source: "jooble-github", last_run: new Date().toISOString(), inserted,
    note: `fetched ${rows.length}; ${trace.join(" | ")}`.slice(0, 500),
  }),
});
console.log(`fetched ${rows.length}, new ${fresh.length}, inserted ${inserted}`);
