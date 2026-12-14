package com.syedtechdevelopers.karachijobs.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.syedtechdevelopers.karachijobs.data.AuthService
import com.syedtechdevelopers.karachijobs.data.NewJob
import com.syedtechdevelopers.karachijobs.data.Report
import com.syedtechdevelopers.karachijobs.data.Repository
import com.syedtechdevelopers.karachijobs.data.Session
import com.syedtechdevelopers.karachijobs.ui.components.Card
import com.syedtechdevelopers.karachijobs.ui.components.EmptyState
import com.syedtechdevelopers.karachijobs.ui.components.FullLoading
import com.syedtechdevelopers.karachijobs.ui.components.KjTextField
import com.syedtechdevelopers.karachijobs.ui.components.PrimaryButton
import com.syedtechdevelopers.karachijobs.ui.components.SecondaryButton
import com.syedtechdevelopers.karachijobs.ui.components.SelectChip
import com.syedtechdevelopers.karachijobs.ui.components.Tag
import com.syedtechdevelopers.karachijobs.ui.theme.KJ
import com.syedtechdevelopers.karachijobs.util.isEmail
import com.syedtechdevelopers.karachijobs.util.timeAgo
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

val JOB_TYPES = listOf("Full-time", "Part-time", "Remote", "Internship", "Contract")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PostJobScreen(editId: Long?, snackbar: SnackbarHostState, onDone: () -> Unit, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val profile = Session.profile.value
    var title by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("Full-time") }
    var salary by remember { mutableStateOf("") }
    var experience by remember { mutableStateOf<String?>(null) }
    var city by remember { mutableStateOf("Karachi") }
    var description by remember { mutableStateOf("") }
    var email by remember { mutableStateOf(profile?.email ?: "") }
    var loading by remember { mutableStateOf(editId != null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(editId) {
        if (editId == null) return@LaunchedEffect
        runCatching { Repository.job(editId) }.onSuccess { j ->
            if (j != null) {
                title = j.title
                type = j.jobType ?: type
                salary = j.salary ?: ""
                experience = j.experience
                city = j.city ?: city
                description = j.description ?: ""
                email = j.contactEmail ?: ""
            }
        }
        loading = false
    }

    Column(Modifier.fillMaxSize().background(KJ.Surface)) {
        TopBar(onBack = onBack, title = if (editId == null) "Post a job" else "Edit job")
        HorizontalDivider(color = KJ.Line)
        if (loading) {
            Box(Modifier.weight(1f)) { FullLoading() }
            return@Column
        }
        Column(Modifier.weight(1f).imePadding().verticalScroll(rememberScrollState()).padding(KJ.screen)) {
            val gap = Modifier.height(KJ.s12)
            KjTextField(title, { if (it.length <= 120) title = it }, "Job title", placeholder = "e.g. Sales Officer")
            Spacer(Modifier.height(KJ.s16))
            Text("Job type", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(KJ.s8))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                JOB_TYPES.forEach { t -> SelectChip(t, type == t) { type = t } }
            }
            Spacer(Modifier.height(KJ.s16))
            Text("Experience needed", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(KJ.s8))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                EXPERIENCE_LEVELS.forEach { e -> SelectChip(e, experience == e) { experience = if (experience == e) null else e } }
            }
            Spacer(Modifier.height(KJ.s16))
            KjTextField(salary, { if (it.length <= 60) salary = it }, "Salary (optional)", placeholder = "e.g. Rs 40,000 - 60,000")
            Spacer(gap)
            KjTextField(city, { city = it }, "City / area", placeholder = "e.g. Karachi, Clifton")
            Spacer(gap)
            KjTextField(description, { if (it.length <= 5000) description = it }, "Job description", singleLine = false, minLines = 6,
                placeholder = "Duties, requirements, timings, benefits...")
            Spacer(gap)
            KjTextField(email, { email = it }, "Contact email (optional)", keyboardType = KeyboardType.Email)
            if (error != null) {
                Spacer(gap)
                Text(error!!, color = KJ.Red, style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.height(KJ.s12))
            Text(
                "Do not ask applicants for money. Jobs that get 5 reports are hidden until reviewed.",
                style = MaterialTheme.typography.bodySmall,
                color = KJ.Text3,
            )
        }
        HorizontalDivider(color = KJ.Line)
        Box(Modifier.navigationBarsPadding().padding(horizontal = KJ.screen, vertical = KJ.s12)) {
            PrimaryButton(if (editId == null) "Post job" else "Save changes", loading = busy, modifier = Modifier.fillMaxWidth(), onClick = {
                error = when {
                    title.trim().length < 3 -> "Please enter a job title."
                    description.trim().length < 30 -> "Please write a description (at least 30 characters)."
                    email.isNotBlank() && !email.isEmail() -> "Please enter a valid email or leave it empty."
                    else -> null
                }
                if (error != null) return@PrimaryButton
                val p = Session.profile.value ?: return@PrimaryButton
                busy = true
                scope.launch {
                    runCatching {
                        if (editId == null) {
                            Repository.postJob(
                                NewJob(
                                    title = title.trim(),
                                    company = p.companyName ?: p.displayName,
                                    city = city.trim().ifBlank { "Karachi" },
                                    description = description.trim(),
                                    salary = salary.trim().ifBlank { null },
                                    jobType = type,
                                    experience = experience,
                                    contactEmail = email.trim().ifBlank { null },
                                    companyId = p.id,
                                ),
                            )
                        } else {
                            Repository.updateJob(editId, buildJsonObject {
                                put("title", title.trim())
                                put("city", city.trim().ifBlank { "Karachi" })
                                put("description", description.trim())
                                put("salary", salary.trim().ifBlank { null })
                                put("job_type", type)
                                put("experience", experience)
                                put("contact_email", email.trim().ifBlank { null })
                            })
                        }
                    }.onSuccess {
                        snackbar.showSnackbar(if (editId == null) "Your job is live" else "Job updated")
                        onDone()
                    }.onFailure { error = AuthService.friendly(it) }
                    busy = false
                }
            })
        }
    }
}

@Composable
fun ApplicantsScreen(jobId: Long, snackbar: SnackbarHostState, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val statuses = remember { mutableStateMapOf<Long, String>() }
    Column(Modifier.fillMaxSize().background(KJ.Bg)) {
        TopBar(onBack = onBack, title = "Applicants")
        HorizontalDivider(color = KJ.Line)
        LoadList(
            key = jobId,
            load = { Repository.applicants(jobId) },
            empty = { EmptyState(Icons.Outlined.Group, "No applicants yet", "When people apply, you'll see their details and CV here.") },
        ) { list, _ ->
            items(list, key = { it.id }) { app ->
                val p = app.profiles
                val status = statuses[app.id] ?: app.status
                Card {
                    Text(p?.fullName ?: "Applicant", style = MaterialTheme.typography.titleMedium)
                    Text(
                        listOfNotNull(p?.field, p?.experience, p?.city).joinToString(" · ").ifBlank { "No details" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = KJ.Text2,
                    )
                    Text("Applied ${timeAgo(app.createdAt)}", style = MaterialTheme.typography.bodySmall, color = KJ.Text3)
                    if (!app.coverNote.isNullOrBlank()) {
                        Spacer(Modifier.height(KJ.s8))
                        Text("\"${app.coverNote}\"", style = MaterialTheme.typography.bodyMedium)
                    }
                    Spacer(Modifier.height(KJ.s12))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val cv = app.cvPath ?: p?.cvPath
                        SecondaryButton("View CV", enabled = cv != null, icon = Icons.Outlined.Description, modifier = Modifier.weight(1f), onClick = {
                            if (cv != null) scope.launch {
                                runCatching { Repository.cvLink(cv) }
                                    .onSuccess {
                                        openUrl(context, it)
                                        if (status == "sent") {
                                            statuses[app.id] = "viewed"
                                            runCatching { Repository.setApplicationStatus(app.id, "viewed") }
                                        }
                                    }
                                    .onFailure { snackbar.showSnackbar(AuthService.friendly(it)) }
                            }
                        })
                        p?.phone?.let { phone ->
                            SecondaryButton("", icon = Icons.Outlined.Call, contentDescription = "Call", onClick = {
                                runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))) }
                            })
                        }
                        p?.email?.let { mail ->
                            SecondaryButton("", icon = Icons.Outlined.Email, contentDescription = "Email", onClick = {
                                runCatching { context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$mail"))) }
                            })
                        }
                    }
                    Spacer(Modifier.height(KJ.s8))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("shortlisted" to "Shortlist", "rejected" to "Not selected").forEach { (value, label) ->
                            SelectChip(label, status == value) {
                                statuses[app.id] = value
                                scope.launch { runCatching { Repository.setApplicationStatus(app.id, value) } }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminScreen(snackbar: SnackbarHostState, onOpenJob: (Long) -> Unit, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var version by remember { mutableIntStateOf(0) }
    val reports = remember { mutableStateMapOf<Long, List<Report>>() }
    Column(Modifier.fillMaxSize().background(KJ.Bg)) {
        TopBar(onBack = onBack, title = "Reported jobs")
        HorizontalDivider(color = KJ.Line)
        LoadList(
            key = version,
            load = { Repository.jobsUnderReview() },
            empty = { EmptyState(Icons.Outlined.Flag, "Nothing to review", "Jobs with 5 or more reports will appear here.") },
        ) { list, _ ->
            items(list, key = { it.id }) { job ->
                LaunchedEffect(job.id) {
                    runCatching { Repository.reportsFor(job.id) }.onSuccess { reports[job.id] = it }
                }
                Card(onClick = { onOpenJob(job.id) }) {
                    Text(job.title, style = MaterialTheme.typography.titleMedium)
                    Text(job.company ?: "-", style = MaterialTheme.typography.bodyMedium, color = KJ.Text2)
                    Spacer(Modifier.height(KJ.s8))
                    Tag("${job.reportCount} reports", color = KJ.Red, background = KJ.RedSoft, icon = Icons.Outlined.Flag)
                    reports[job.id]?.groupingBy { it.reason }?.eachCount()?.forEach { (reason, n) ->
                        Text("• $reason ($n)", style = MaterialTheme.typography.bodySmall, color = KJ.Text2, modifier = Modifier.padding(top = 4.dp))
                    }
                    reports[job.id]?.mapNotNull { it.details }?.take(3)?.forEach {
                        Text("\"$it\"", style = MaterialTheme.typography.bodySmall, color = KJ.Text3, modifier = Modifier.padding(top = 2.dp))
                    }
                    Spacer(Modifier.height(KJ.s12))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrimaryButton("Approve", icon = Icons.Outlined.Check, container = KJ.Green, modifier = Modifier.weight(1f), onClick = {
                            scope.launch {
                                runCatching { Repository.reviewJob(job.id, approve = true) }
                                    .onSuccess { snackbar.showSnackbar("Job approved and visible again") }
                                    .onFailure { snackbar.showSnackbar(AuthService.friendly(it)) }
                                version++
                            }
                        })
                        PrimaryButton("Reject", icon = Icons.Outlined.Close, container = KJ.Red, modifier = Modifier.weight(1f), onClick = {
                            scope.launch {
                                runCatching { Repository.reviewJob(job.id, approve = false) }
                                    .onSuccess { snackbar.showSnackbar("Job rejected and hidden") }
                                    .onFailure { snackbar.showSnackbar(AuthService.friendly(it)) }
                                version++
                            }
                        })
                    }
                }
            }
        }
    }
}
