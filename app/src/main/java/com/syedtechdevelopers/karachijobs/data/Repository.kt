package com.syedtechdevelopers.karachijobs.data

import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.postgrest.query.filter.FilterOperator
import io.github.jan.supabase.storage.storage
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.time.Duration.Companion.hours

/** All reads and writes the app makes. Row Level Security on Supabase decides what each user may do. */
object Repository {
    private val db get() = Backend.client.postgrest
    private val storage get() = Backend.client.storage
    private fun uid(): String = Backend.client.auth.currentUserOrNull()?.id ?: error("Please log in first")

    const val PAGE_SIZE = 20
    const val TYPE_DIRECT = "Direct"

    /** A company can have this many active (not expired, not rejected) jobs at a time. */
    const val MAX_ACTIVE_JOBS = 3

    // ---------- Jobs ----------

    suspend fun jobs(query: String, type: String?, page: Int): List<Job> {
        val from = page * PAGE_SIZE
        return db.from("jobs").select {
            filter {
                eq("status", "active")
                val q = query.trim().replace(Regex("[%,()*]"), " ").trim()
                if (q.isNotEmpty()) {
                    or {
                        ilike("title", "%$q%")
                        ilike("company", "%$q%")
                        ilike("description", "%$q%")
                    }
                }
                when (type) {
                    null -> Unit
                    TYPE_DIRECT -> filterNot("company_id", FilterOperator.IS, "null")
                    else -> ilike("job_type", "%$type%")
                }
            }
            order("posted_at", Order.DESCENDING)
            range(from.toLong(), (from + PAGE_SIZE - 1).toLong())
        }.decodeList<Job>()
    }

    suspend fun job(id: Long): Job? =
        db.from("jobs").select { filter { eq("id", id) } }.decodeSingleOrNull<Job>()

    suspend fun myPostedJobs(): List<Job> =
        db.from("jobs").select {
            filter { eq("company_id", uid()) }
            order("posted_at", Order.DESCENDING)
        }.decodeList<Job>()

    suspend fun postJob(job: NewJob): Job =
        db.from("jobs").insert(job) { select() }.decodeSingle<Job>()

    suspend fun updateJob(id: Long, values: JsonObject) {
        db.from("jobs").update(values) { filter { eq("id", id) } }
    }

    suspend fun deleteJob(id: Long) {
        db.from("jobs").delete { filter { eq("id", id) } }
    }

    // ---------- Saved ----------

    suspend fun savedIds(): Set<Long> =
        db.from("saved_jobs").select(Columns.list("job_id")).decodeList<SavedJob>().map { it.jobId }.toSet()

    suspend fun savedJobs(): List<Job> =
        db.from("saved_jobs").select(Columns.raw("job_id, jobs(*)")) {
            order("created_at", Order.DESCENDING)
        }.decodeList<SavedJob>().mapNotNull { it.jobs }

    suspend fun save(jobId: Long) {
        db.from("saved_jobs").upsert(NewSaved(jobId)) { ignoreDuplicates = true }
    }

    suspend fun unsave(jobId: Long) {
        db.from("saved_jobs").delete { filter { eq("job_id", jobId) } }
    }

    // ---------- Applications ----------

    suspend fun appliedIds(): Set<Long> =
        db.from("applications").select(Columns.list("id, job_id, user_id")) {
            filter { eq("user_id", uid()) }
        }.decodeList<Application>().map { it.jobId }.toSet()

    suspend fun myApplications(): List<Application> =
        db.from("applications").select(Columns.raw("*, jobs(*)")) {
            filter { eq("user_id", uid()) }
            order("created_at", Order.DESCENDING)
        }.decodeList<Application>()

    suspend fun apply(jobId: Long, external: Boolean, note: String?, cvPath: String?) {
        db.from("applications").upsert(
            NewApplication(jobId, if (external) "external" else "in_app", note?.takeIf { it.isNotBlank() }, cvPath),
        ) {
            onConflict = "job_id,user_id"
            ignoreDuplicates = true
        }
    }

    suspend fun applicants(jobId: Long): List<Application> =
        db.from("applications").select(Columns.raw("*, profiles(*)")) {
            filter {
                eq("job_id", jobId)
                eq("kind", "in_app")
            }
            order("created_at", Order.DESCENDING)
        }.decodeList<Application>()

    suspend fun setApplicationStatus(id: Long, status: String) {
        db.from("applications").update(buildJsonObject { put("status", status) }) { filter { eq("id", id) } }
    }

    // ---------- Reports / admin ----------

    suspend fun report(jobId: Long, reason: String, details: String?) {
        db.from("reports").upsert(NewReport(jobId, reason, details?.takeIf { it.isNotBlank() })) {
            onConflict = "job_id,reporter_id"
            ignoreDuplicates = true
        }
    }

    suspend fun jobsUnderReview(): List<Job> =
        db.from("jobs").select {
            filter { eq("status", "under_review") }
            order("report_count", Order.DESCENDING)
        }.decodeList<Job>()

    suspend fun reportsFor(jobId: Long): List<Report> =
        db.from("reports").select(Columns.list("reason, details")) { filter { eq("job_id", jobId) } }
            .decodeList<Report>()

    suspend fun reviewJob(jobId: Long, approve: Boolean) {
        db.rpc("admin_review_job", buildJsonObject {
            put("p_job", jobId)
            put("p_approve", approve)
        })
    }

    // ---------- Profile ----------

    suspend fun myProfile(): Profile? {
        val id = Backend.client.auth.currentUserOrNull()?.id ?: return null
        return db.from("profiles").select { filter { eq("id", id) } }.decodeSingleOrNull<Profile>()
    }

    suspend fun updateProfile(values: JsonObject) {
        db.from("profiles").update(values) { filter { eq("id", uid()) } }
    }

    // ---------- Files ----------

    /** Uploads the user's CV to cvs/<uid>/cv.<ext> and stores the path on the profile. */
    suspend fun uploadCv(bytes: ByteArray, fileName: String, ext: String): String {
        val path = "${uid()}/cv.$ext"
        val old = myProfile()?.cvPath
        storage.from(Backend.CV_BUCKET).upload(path, bytes) { upsert = true }
        if (old != null && old != path) runCatching { storage.from(Backend.CV_BUCKET).delete(old) }
        updateProfile(buildJsonObject {
            put("cv_path", path)
            put("cv_name", fileName)
        })
        return path
    }

    suspend fun uploadLogo(bytes: ByteArray, ext: String): String {
        val path = "${uid()}/logo-${System.currentTimeMillis()}.$ext"
        val bucket = storage.from(Backend.LOGO_BUCKET)
        bucket.upload(path, bytes) { upsert = true }
        val url = bucket.publicUrl(path)
        updateProfile(buildJsonObject { put("logo_url", url) })
        return url
    }

    suspend fun cvLink(path: String): String =
        storage.from(Backend.CV_BUCKET).createSignedUrl(path, 1.hours)

    suspend fun deleteMyFiles() {
        val id = uid()
        for (bucket in listOf(Backend.CV_BUCKET, Backend.LOGO_BUCKET)) {
            runCatching {
                val b = storage.from(bucket)
                val names = b.list(id).map { "$id/${it.name}" }
                if (names.isNotEmpty()) b.delete(names)
            }
        }
    }

    suspend fun deleteAccount() {
        deleteMyFiles()
        db.rpc("delete_my_account")
        Backend.client.auth.signOut()
    }
}
