package com.syedtechdevelopers.karachijobs.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.syedtechdevelopers.karachijobs.ads.Ads
import com.syedtechdevelopers.karachijobs.data.AuthService
import com.syedtechdevelopers.karachijobs.data.Job
import com.syedtechdevelopers.karachijobs.data.Repository
import com.syedtechdevelopers.karachijobs.data.Session
import com.syedtechdevelopers.karachijobs.ui.components.CompanyLogo
import com.syedtechdevelopers.karachijobs.ui.components.EmptyState
import com.syedtechdevelopers.karachijobs.ui.components.FullLoading
import com.syedtechdevelopers.karachijobs.ui.components.KjTextField
import com.syedtechdevelopers.karachijobs.ui.components.PrimaryButton
import com.syedtechdevelopers.karachijobs.ui.components.SecondaryButton
import com.syedtechdevelopers.karachijobs.ui.components.Tag
import com.syedtechdevelopers.karachijobs.ui.theme.KJ
import com.syedtechdevelopers.karachijobs.util.timeAgo
import kotlinx.coroutines.launch

val REPORT_REASONS = listOf(
    "Fake or scam job",
    "Asks for money / fees",
    "Wrong or misleading details",
    "Offensive content",
    "Job already filled",
    "Other",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JobDetailScreen(
    jobId: Long,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    requireLogin: (String, () -> Unit) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val saved by Session.saved.collectAsState()
    val applied by Session.applied.collectAsState()
    val signedIn by Session.signedIn.collectAsState()

    var job by remember { mutableStateOf<Job?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var menu by remember { mutableStateOf(false) }
    var showApply by remember { mutableStateOf(false) }
    var showReport by remember { mutableStateOf(false) }

    LaunchedEffect(jobId) {
        loading = true
        runCatching { Repository.job(jobId) }
            .onSuccess { job = it; error = if (it == null) "This job is no longer available." else null }
            .onFailure { error = AuthService.friendly(it) }
        loading = false
    }

    // Back from the apply page: show the interstitial if one is due
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME) Ads.showInterstitialIfPending(context.findActivity())
        }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }

    fun openExternal(j: Job) {
        val link = j.applyLink ?: return
        scope.launch { runCatching { Repository.apply(j.id, external = true, note = null, cvPath = null) } }
        Session.markApplied(j.id)
        Ads.onApplied()
        Ads.skipNextAppOpen = true
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link))) }
            .onFailure { scope.launch { snackbar.showSnackbar("No browser found to open the job link") } }
    }

    fun startApply() {
        val j = job ?: return
        val p = Session.profile.value
        if (p?.isCompany == true) {
            scope.launch { snackbar.showSnackbar("Company accounts can't apply to jobs") }
            return
        }
        if (j.isCompanyPost) showApply = true else openExternal(j)
    }

    Column(Modifier.fillMaxSize().background(KJ.Surface)) {
        TopBar(
            onBack = onBack,
            actions = {
                IconButton(onClick = {
                    val j = job ?: return@IconButton
                    val text = "${j.title} at ${j.company ?: "a company"} in Karachi\n${j.applyLink ?: "Find it on the Karachi Jobs app"}"
                    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Share job"))
                }) { Icon(Icons.Outlined.Share, "Share") }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, "More") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, containerColor = KJ.Surface) {
                        DropdownMenuItem(
                            text = { Text("Report this job") },
                            leadingIcon = { Icon(Icons.Outlined.Flag, null, tint = KJ.Red) },
                            onClick = {
                                menu = false
                                if (signedIn) showReport = true
                                else requireLogin("Log in to report a job. This keeps reports honest.") { showReport = true }
                            },
                        )
                    }
                }
            },
        )
        HorizontalDivider(color = KJ.Line)

        val j = job
        when {
            loading -> Box(Modifier.weight(1f)) { FullLoading() }
            j == null -> Box(Modifier.weight(1f)) {
                EmptyState(Icons.Outlined.Info, "Job not found", error ?: "", action = "Go back", onAction = onBack)
            }
            else -> {
                Column(
                    Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(KJ.screen),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CompanyLogo(j.company, j.companyLogo, 56.dp)
                        Spacer(Modifier.width(KJ.s12))
                        Column(Modifier.weight(1f)) {
                            Text(j.company ?: "Company not listed", style = MaterialTheme.typography.titleSmall, color = KJ.Text2)
                            Text(
                                if (j.isCompanyPost) "Posted on Karachi Jobs" else "via ${j.source ?: "job site"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = KJ.Text3,
                            )
                        }
                    }
                    Spacer(Modifier.height(KJ.s16))
                    Text(j.title, style = MaterialTheme.typography.headlineSmall)
                    Spacer(Modifier.height(KJ.s12))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Tag(j.city ?: "Karachi", icon = Icons.Outlined.Place)
                        j.jobType?.let { Tag(it, icon = Icons.Outlined.WorkOutline) }
                        j.experience?.takeIf { it.isNotBlank() }?.let { Tag(it, icon = Icons.Outlined.WorkspacePremium) }
                        j.salary?.takeIf { it.isNotBlank() }?.let { Tag(it, color = KJ.Green, background = KJ.GreenSoft, icon = Icons.Outlined.Payments) }
                        timeAgo(j.postedAt).takeIf { it.isNotBlank() }?.let { Tag(it, icon = Icons.Outlined.Schedule) }
                        if (j.isCompanyPost) Tag("Easy apply", color = KJ.Brand, background = KJ.BrandSoft, icon = Icons.Outlined.Verified)
                    }
                    if (j.status != "active") {
                        Spacer(Modifier.height(KJ.s12))
                        StatusBanner(j.status)
                    }
                    if (j.jobType.equals("Government", ignoreCase = true)) {
                        Spacer(Modifier.height(KJ.s12))
                        GovernmentDisclaimer(j.applyLink)
                    }
                    Spacer(Modifier.height(KJ.s24))
                    Text("Job description", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(KJ.s8))
                    Text(
                        j.description?.takeIf { it.isNotBlank() } ?: "No description was provided. Tap Apply to see the full details.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = KJ.Text,
                    )
                    if (!j.isCompanyPost) {
                        Spacer(Modifier.height(KJ.s16))
                        Text(
                            "This job is from ${j.source ?: "another job site"}. Apply opens the original page.",
                            style = MaterialTheme.typography.bodySmall,
                            color = KJ.Text3,
                        )
                        j.applyLink?.let { link ->
                            Spacer(Modifier.height(KJ.s8))
                            Text(
                                "Source: ${j.source ?: "original job page"}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = KJ.Brand,
                                textDecoration = TextDecoration.Underline,
                                modifier = Modifier.clickable {
                                    Ads.skipNextAppOpen = true
                                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link))) }
                                },
                            )
                        }
                    }
                    Spacer(Modifier.height(KJ.s16))
                    SafetyNote()
                }
                HorizontalDivider(color = KJ.Line)
                val isSaved = j.id in saved
                val isApplied = j.id in applied
                Row(
                    Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = KJ.screen, vertical = KJ.s12),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SecondaryButton(
                        text = if (isSaved) "Saved" else "Save",
                        icon = if (isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                        color = if (isSaved) KJ.Brand else KJ.Navy,
                        onClick = {
                            val action = { scope.launch { runCatching { Session.toggleSave(j.id) } }; Unit }
                            if (signedIn) action() else requireLogin("Log in to save this job.", action)
                        },
                    )
                    Spacer(Modifier.width(KJ.s12))
                    PrimaryButton(
                        text = when {
                            isApplied && j.isCompanyPost -> "Applied"
                            j.isCompanyPost -> "Apply now"
                            else -> "Apply on company site"
                        },
                        icon = when {
                            isApplied && j.isCompanyPost -> Icons.Outlined.CheckCircle
                            j.isCompanyPost -> Icons.Outlined.Send
                            else -> Icons.AutoMirrored.Outlined.OpenInNew
                        },
                        enabled = !(isApplied && j.isCompanyPost) && j.status == "active" && (j.isCompanyPost || j.applyLink != null),
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (signedIn) startApply()
                            else requireLogin("Log in or create a free account to apply.") { startApply() }
                        },
                    )
                }
            }
        }
    }

    val current = job
    if (showApply && current != null) {
        ApplySheet(
            job = current,
            onDismiss = { showApply = false },
            onApplied = {
                showApply = false
                Session.markApplied(current.id)
                Ads.onApplied()
                scope.launch { snackbar.showSnackbar("Application sent to ${current.company ?: "the company"}") }
                Ads.showInterstitialIfPending(context.findActivity())
            },
        )
    }
    if (showReport && current != null) {
        ReportSheet(
            jobId = current.id,
            onDismiss = { showReport = false },
            onDone = {
                showReport = false
                scope.launch { snackbar.showSnackbar("Thanks. We'll review this job.") }
            },
        )
    }
}

@Composable
fun TopBar(onBack: (() -> Unit)?, title: String? = null, actions: @Composable () -> Unit = {}) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(KJ.Surface)
            .statusBarsPadding()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") }
        } else {
            Spacer(Modifier.width(12.dp))
        }
        Text(
            title ?: "",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f).padding(start = 4.dp),
            maxLines = 1,
        )
        actions()
    }
}

@Composable
private fun SafetyNote() {
    Row(
        Modifier
            .fillMaxWidth()
            .background(KJ.AmberSoft, KJ.field)
            .padding(KJ.s12),
    ) {
        Icon(Icons.Outlined.Info, null, tint = KJ.Amber, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(KJ.s8))
        Text(
            "Never pay money to get a job. If an employer asks for fees, report the job.",
            style = MaterialTheme.typography.bodySmall,
            color = KJ.Amber,
        )
    }
}

@Composable
fun StatusBanner(status: String) {
    val (text, fg, bg) = when (status) {
        "under_review" -> Triple("Under review: this job was reported several times and is hidden until an admin checks it.", KJ.Amber, KJ.AmberSoft)
        "rejected" -> Triple("Removed: an admin rejected this job after reports.", KJ.Red, KJ.RedSoft)
        else -> Triple(status, KJ.Text2, KJ.Bg)
    }
    Text(text, color = fg, style = MaterialTheme.typography.bodySmall, modifier = Modifier.fillMaxWidth().background(bg, KJ.field).padding(KJ.s12))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ApplySheet(job: Job, onDismiss: () -> Unit, onApplied: () -> Unit) {
    val scope = rememberCoroutineScope()
    val profile by Session.profile.collectAsState()
    var note by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var uploading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = KJ.Surface) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = KJ.s24)
                .padding(bottom = KJ.s24),
        ) {
            Text("Apply to ${job.company ?: "this company"}", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(4.dp))
            Text(job.title, style = MaterialTheme.typography.bodyMedium, color = KJ.Text2)
            Spacer(Modifier.height(KJ.s20))

            val p = profile
            Text("Your details", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(KJ.s8))
            Text(
                listOfNotNull(p?.fullName, p?.email, p?.phone).joinToString("\n"),
                style = MaterialTheme.typography.bodyMedium,
                color = KJ.Text2,
            )
            Spacer(Modifier.height(KJ.s16))
            Text("CV", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(KJ.s8))
            FilePickRow(
                label = if (uploading) "Uploading..." else "Upload your CV",
                hint = "PDF, Word, PNG or JPG, max 2 MB",
                file = if (uploading) null else p?.cvName ?: p?.cvPath?.substringAfterLast('/'),
                image = false,
                onPicked = { f ->
                    uploading = true
                    error = null
                    scope.launch {
                        runCatching { Repository.uploadCv(f.bytes, f.name, f.ext) }
                            .onSuccess { Session.refresh() }
                            .onFailure { error = AuthService.friendly(it) }
                        uploading = false
                    }
                },
                onError = { error = it },
            )
            Spacer(Modifier.height(KJ.s16))
            KjTextField(note, { if (it.length <= 1000) note = it }, "Short message (optional)", singleLine = false, minLines = 3,
                placeholder = "Why are you a good fit?")
            if (error != null) {
                Spacer(Modifier.height(KJ.s8))
                Text(error!!, color = KJ.Red, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(KJ.s20))
            PrimaryButton(
                "Send application",
                loading = busy,
                enabled = !uploading,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    if (p?.cvPath == null) {
                        error = "Please upload your CV first."
                        return@PrimaryButton
                    }
                    busy = true
                    scope.launch {
                        runCatching { Repository.apply(job.id, external = false, note = note, cvPath = p?.cvPath) }
                            .onSuccess { onApplied() }
                            .onFailure { error = AuthService.friendly(it) }
                        busy = false
                    }
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReportSheet(jobId: Long, onDismiss: () -> Unit, onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    var reason by remember { mutableStateOf<String?>(null) }
    var details by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = KJ.Surface) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = KJ.s24)
                .padding(bottom = KJ.s24),
        ) {
            Text("Report job", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(4.dp))
            Text("What's wrong with this job?", style = MaterialTheme.typography.bodyMedium, color = KJ.Text2)
            Spacer(Modifier.height(KJ.s12))
            REPORT_REASONS.forEach { r ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .selectable(selected = reason == r, role = Role.RadioButton, onClick = { reason = r })
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = reason == r, onClick = null, colors = RadioButtonDefaults.colors(selectedColor = KJ.Brand))
                    Spacer(Modifier.width(KJ.s12))
                    Text(r, style = MaterialTheme.typography.bodyLarge)
                }
            }
            Spacer(Modifier.height(KJ.s12))
            KjTextField(details, { if (it.length <= 500) details = it }, "More details (optional)", singleLine = false, minLines = 2)
            if (error != null) {
                Spacer(Modifier.height(KJ.s8))
                Text(error!!, color = KJ.Red, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(KJ.s20))
            PrimaryButton("Submit report", loading = busy, enabled = reason != null, container = KJ.Red, modifier = Modifier.fillMaxWidth(), onClick = {
                busy = true
                scope.launch {
                    runCatching { Repository.report(jobId, reason!!, details) }
                        .onSuccess { onDone() }
                        .onFailure { error = AuthService.friendly(it) }
                    busy = false
                }
            })
            Spacer(Modifier.height(KJ.s8))
            Text(
                "Jobs with 5 reports are hidden and checked by our team.",
                style = MaterialTheme.typography.bodySmall,
                color = KJ.Text3,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}


/**
 * Play Misleading Claims policy: government listings must show their official source
 * and say plainly that the app is not a government entity.
 */
@Composable
private fun GovernmentDisclaimer(sourceUrl: String?) {
    val uri = androidx.compose.ui.platform.LocalUriHandler.current
    Column(
        Modifier
            .fillMaxWidth()
            .background(KJ.AmberSoft, androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
            .padding(KJ.s12),
    ) {
        Text(
            "Karachi Jobs is a private app. It is not a government app and does not represent any government entity. Always check details and apply on the official website.",
            style = MaterialTheme.typography.bodySmall,
            color = KJ.Amber,
        )
        val link = sourceUrl?.takeIf { it.startsWith("http") }
        if (link != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                "Original advertisement: $link",
                style = MaterialTheme.typography.bodySmall,
                color = KJ.Brand,
                textDecoration = TextDecoration.Underline,
                modifier = Modifier.clickable { runCatching { uri.openUri(link) } },
            )
        }
    }
}
