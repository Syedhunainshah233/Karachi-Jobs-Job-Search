const K = process.env.JOOBLE_API_KEY;
for (const host of ["jooble.org", "pk.jooble.org"]) for (const location of ["Karachi", "Karachi, Pakistan", "Pakistan"]) {
  const r = await fetch(`https://${host}/api/${K}`, { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify({ keywords: "sales", location }) });
  const t = await r.text(); let n = "?"; try { const j = JSON.parse(t); n = `${j.totalCount} first=${j.jobs?.[0]?.location}`; } catch { n = t.slice(0, 80); }
  console.log("PROBE", host, JSON.stringify(location), r.status, n);
}
