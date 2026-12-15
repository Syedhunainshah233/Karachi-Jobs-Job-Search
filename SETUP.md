# Karachi Jobs : setup steps (one time)

App code: `app/` (Kotlin + Jetpack Compose). Backend: `supabase/`.
Every push builds a test APK in GitHub Actions (Actions tab > latest run > Artifacts).

## 1. Database (Supabase > SQL Editor)
1. Open `supabase/setup_all.sql` (both migrations in one file), copy everything, paste in a new query, Run.
2. Make yourself admin (after you register in the app once):
   `update public.profiles set is_admin = true where email = 'YOUR_EMAIL';`

## 2. Job fetcher (Supabase > Edge Functions)
1. Deploy a new function named `fetch-jobs` with the code from `supabase/functions/fetch-jobs/index.ts`.
2. In the function's settings turn **Verify JWT** OFF (pg_cron calls it without a user; the function limits itself to one run per 5 h / 20 h).
3. Edge Functions > Secrets: add `JOOBLE_API_KEY`, `JSEARCH_API_KEY` and `SKILLZDUNYA_API_KEY` (free key from skillzdunya.com/api-access; each SkillzDunya job must link to its source_url).
4. (Schedules are already in `setup_all.sql`.)
5. Test once: SQL Editor > `select net.http_post(url := 'https://gjmdgnqcqkytdjetbndm.supabase.co/functions/v1/fetch-jobs?source=jooble');`
   then `select * from fetch_runs;` and `select count(*) from jobs;`

## 3. Auth (Supabase > Authentication > URL Configuration)
- Site URL: `https://syedhunainshah233.github.io/Karachi-Jobs-Job-Search/auth.html`
- Redirect URLs: add the same URL.

## 4. Google sign-in on Android (Google Cloud Console > Credentials)
Same project as the Web client. Create credentials > OAuth client ID > Android:
- Package name: `com.syedtechdevelopers.karachijobs`
- SHA-1 (test key in `keystore/debug.keystore`): `9C:ED:C8:25:4C:8A:BA:38:75:8B:32:EA:88:8A:11:69:DE:63:79:3A`
- Later, for Play Store builds, add another Android client with the **App signing key SHA-1** from Play Console > Setup > App integrity.

## 5. Publishable key
`supabaseKey` in `gradle.properties` and `SUPABASE_KEY` in `docs/auth.html` need the project's publishable (anon) key from
Supabase > Project Settings > API Keys. It is safe to ship in an app; Row Level Security protects the data.
Never put the service_role / secret key anywhere in the app or repo.

## Ads
Only Google TEST ad units are used (`ads/AdIds.kt`, test App ID in `AndroidManifest.xml`).
Real IDs are switched in only when the owner says so.
