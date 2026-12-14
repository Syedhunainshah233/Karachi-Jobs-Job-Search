package com.syedtechdevelopers.karachijobs.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Job(
    val id: Long,
    val title: String,
    val company: String? = null,
    val city: String? = null,
    val description: String? = null,
    val source: String? = null,
    @SerialName("apply_link") val applyLink: String? = null,
    @SerialName("posted_at") val postedAt: String? = null,
    @SerialName("company_id") val companyId: String? = null,
    @SerialName("company_logo") val companyLogo: String? = null,
    val salary: String? = null,
    @SerialName("job_type") val jobType: String? = null,
    val experience: String? = null,
    @SerialName("contact_email") val contactEmail: String? = null,
    val status: String = "active",
    @SerialName("report_count") val reportCount: Int = 0,
    @SerialName("expires_at") val expiresAt: String? = null,
) {
    val isExpired: Boolean
        get() = expiresAt?.let { runCatching { java.time.OffsetDateTime.parse(it).isBefore(java.time.OffsetDateTime.now()) }.getOrNull() } ?: false

    /** Posted by a company inside the app (apply in-app), not fetched from a job site. */
    val isCompanyPost: Boolean get() = companyId != null
}

@Serializable
data class NewJob(
    val title: String,
    val company: String,
    val city: String,
    val description: String,
    val salary: String?,
    @SerialName("job_type") val jobType: String?,
    val experience: String?,
    @SerialName("contact_email") val contactEmail: String?,
    @SerialName("apply_link") val applyLink: String? = null,
    @SerialName("company_id") val companyId: String,
)

@Serializable
data class Profile(
    val id: String,
    val role: String? = null,
    val email: String? = null,
    @SerialName("full_name") val fullName: String? = null,
    val phone: String? = null,
    val city: String? = null,
    val field: String? = null,
    val experience: String? = null,
    @SerialName("cv_path") val cvPath: String? = null,
    @SerialName("cv_name") val cvName: String? = null,
    @SerialName("company_name") val companyName: String? = null,
    @SerialName("contact_person") val contactPerson: String? = null,
    val website: String? = null,
    val address: String? = null,
    @SerialName("logo_url") val logoUrl: String? = null,
    @SerialName("is_admin") val isAdmin: Boolean = false,
) {
    val isCompany: Boolean get() = role == ROLE_COMPANY
    val isSeeker: Boolean get() = role == ROLE_SEEKER
    val displayName: String get() = (if (isCompany) companyName else fullName)?.takeIf { it.isNotBlank() } ?: email ?: "User"

    companion object {
        const val ROLE_SEEKER = "job_seeker"
        const val ROLE_COMPANY = "company"
    }
}

@Serializable
data class Application(
    val id: Long,
    @SerialName("job_id") val jobId: Long,
    @SerialName("user_id") val userId: String,
    val kind: String = "in_app",
    @SerialName("cover_note") val coverNote: String? = null,
    @SerialName("cv_path") val cvPath: String? = null,
    val status: String = "sent",
    @SerialName("created_at") val createdAt: String? = null,
    val jobs: Job? = null,
    val profiles: Profile? = null,
)

@Serializable
data class NewApplication(
    @SerialName("job_id") val jobId: Long,
    val kind: String,
    @SerialName("cover_note") val coverNote: String? = null,
    @SerialName("cv_path") val cvPath: String? = null,
)

@Serializable
data class SavedJob(
    @SerialName("job_id") val jobId: Long,
    val jobs: Job? = null,
)

@Serializable
data class NewSaved(@SerialName("job_id") val jobId: Long)

@Serializable
data class NewReport(
    @SerialName("job_id") val jobId: Long,
    val reason: String,
    val details: String? = null,
)

@Serializable
data class Report(
    val reason: String,
    val details: String? = null,
)
