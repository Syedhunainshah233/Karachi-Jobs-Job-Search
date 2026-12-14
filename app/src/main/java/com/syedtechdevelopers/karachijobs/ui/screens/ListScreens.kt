package com.syedtechdevelopers.karachijobs.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PostAdd
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.syedtechdevelopers.karachijobs.data.Application
import com.syedtechdevelopers.karachijobs.data.AuthService
import com.syedtechdevelopers.karachijobs.data.Job
import com.syedtechdevelopers.karachijobs.data.Repository
import com.syedtechdevelopers.karachijobs.data.Session
import com.syedtechdevelopers.karachijobs.ui.components.EmptyState
import com.syedtechdevelopers.karachijobs.ui.components.FullLoading
import com.syedtechdevelopers.karachijobs.ui.components.JobCard
import com.syedtechdevelopers.karachijobs.ui.components.PrimaryButton
import com.syedtechdevelopers.karachijobs.ui.components.SecondaryButton
import com.syedtechdevelopers.karachijobs.ui.components.Tag
import com.syedtechdevelopers.karachijobs.ui.theme.KJ
import kotlinx.coroutines.launch

@Composable
fun ScreenTitle(title: String, subtitle: String? = null) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(KJ.Surface)
            .statusBarsPadding()
            .padding(horizontal = KJ.screen, vertical = KJ.s16),
    ) {
        Text(title, style = MaterialTheme.typography.headlineSmall)
        if (subtitle != null) {
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = KJ.Text2)
        }
    }
    HorizontalDivider(color = KJ.Line)
}

/** Generic loader for "load a list, show it, pull to refresh". */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> LoadList(
    key: Any?,
    load: suspend () -> List<T>,
    empty: @Composable () -> Unit,
    content: androidx.compose.foundation.lazy.LazyListScope.(List<T>, () -> Unit) -> Unit,
) {
    var items by remember { mutableStateOf<List<T>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var refreshing by remember { mutableStateOf(false) }
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(key, tick) {
        runCatching { load() }
            .onSuccess { items = it; error = null }
            .onFailure { error = AuthService.friendly(it) }
        refreshing = false
    }
    val reload: () -> Unit = { refreshing = true; tick++ }
    PullToRefreshBox(isRefreshing = refreshing, onRefresh = reload, modifier = Modifier.fillMaxSize()) {
        val list = items
        when {
            list == null && error == null -> FullLoading()
            list == null -> LazyColumn(Modifier.fillMaxSize()) {
                item { EmptyState(Icons.Outlined.Lock, "Couldn't load", error ?: "", action = "Try again", onAction = reload) }
            }
            list.isEmpty() -> LazyColumn(Modifier.fillMaxSize()) { item { empty() } }
            else -> LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(KJ.screen),
                verticalArrangement = Arrangement.spacedBy(KJ.s12),
            ) { content(list, reload) }
        }
    }
}

@Composable
fun SignedOutPrompt(title: String, message: String, onLogin: () -> Unit) {
    EmptyState(Icons.Outlined.Lock, title, message, action = "Log in or sign up", onAction = onLogin)
}

@Composable
fun SavedScreen(onOpenJob: (Long) -> Unit, onLogin: () -> Unit) {
    val signedIn by Session.signedIn.collectAsState()
    val saved by Session.saved.collectAsState()
    val applied by Session.applied.collectAsState()
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().background(KJ.Bg)) {
        ScreenTitle("Saved jobs")
        if (!signedIn) {
            SignedOutPrompt("Save jobs for later", "Log in to save jobs and find them here anytime.", onLogin)
            return@Column
        }
        LoadList(
            key = saved.size,
            load = { Repository.savedJobs() },
            empty = { EmptyState(Icons.Outlined.BookmarkBorder, "No saved jobs yet", "Tap the bookmark on any job to save it here.") },
        ) { list, _ ->
            items(list.filter { it.id in saved }, key = { it.id }) { job ->
                JobCard(job, saved = true, applied = job.id in applied, onClick = { onOpenJob(job.id) },
                    onToggleSave = { scope.launch { runCatching { Session.toggleSave(job.id) } } })
            }
        }
    }
}

private fun statusTag(status: String): Triple<String, androidx.compose.ui.graphics.Color, androidx.compose.ui.graphics.Color> = when (status) {
    "viewed" -> Triple("Viewed", KJ.Brand, KJ.BrandSoft)
    "shortlisted" -> Triple("Shortlisted", KJ.Green, KJ.GreenSoft)
    "rejected" -> Triple("Not selected", KJ.Red, KJ.RedSoft)
    else -> Triple("Sent", KJ.Text2, KJ.Bg)
}

@Composable
fun ApplicationsScreen(onOpenJob: (Long) -> Unit, onLogin: () -> Unit) {
    val signedIn by Session.signedIn.collectAsState()
    val applied by Session.applied.collectAsState()
    Column(Modifier.fillMaxSize().background(KJ.Bg)) {
        ScreenTitle("My applications")
        if (!signedIn) {
            SignedOutPrompt("Track your applications", "Log in to see every job you applied to.", onLogin)
            return@Column
        }
        LoadList(
            key = applied.size,
            load = { Repository.myApplications() },
            empty = { EmptyState(Icons.Outlined.Send, "No applications yet", "Jobs you apply to will show up here.") },
        ) { list, _ ->
            items(list, key = { it.id }) { app ->
                val job = app.jobs
                if (job != null) {
                    val info = if (app.kind == "external") "Opened company site" else null
                    Column {
                        JobCard(job, saved = false, applied = false, onClick = { onOpenJob(job.id) }, onToggleSave = null, trailingInfo = info)
                        if (app.kind == "in_app") {
                            val (t, fg, bg) = statusTag(app.status)
                            Spacer(Modifier.height(6.dp))
                            Row { Tag("Status: $t", color = fg, background = bg) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MyJobsScreen(onOpenJob: (Long) -> Unit, onPost: () -> Unit, onEdit: (Long) -> Unit, onApplicants: (Long) -> Unit) {
    val scope = rememberCoroutineScope()
    var confirmDelete by remember { mutableStateOf<Job?>(null) }
    var version by remember { mutableIntStateOf(0) }
    var active by remember { mutableStateOf<Int?>(null) }
    val max = Repository.MAX_ACTIVE_JOBS
    Column(Modifier.fillMaxSize().background(KJ.Bg)) {
        ScreenTitle("My job posts", "Jobs go live right away. Up to $max active jobs at a time.")
        Column(Modifier.padding(horizontal = KJ.screen, vertical = KJ.s12)) {
            val full = (active ?: 0) >= max
            PrimaryButton(
                if (full) "Limit reached ($max/$max)" else "Post a new job",
                onClick = onPost,
                enabled = !full,
                icon = Icons.Outlined.Add,
                modifier = Modifier.fillMaxWidth(),
            )
            active?.let { n ->
                Spacer(Modifier.height(6.dp))
                Text(
                    if (n >= max) "You have $n of $max active jobs. Delete an old job to post a new one."
                    else "$n of $max active jobs used",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (n >= max) KJ.Amber else KJ.Text2,
                )
            }
        }
        LoadList(
            key = version,
            load = {
                Repository.myPostedJobs().also { list ->
                    active = list.count { it.status != "rejected" && !it.isExpired }
                }
            },
            empty = { EmptyState(Icons.Outlined.PostAdd, "No jobs posted yet", "Post your first job. It's free and goes live right away.") },
        ) { list, _ ->
            items(list, key = { it.id }) { job ->
                Column {
                    JobCard(job, saved = false, applied = false, onClick = { onOpenJob(job.id) }, onToggleSave = null, trailingInfo = "")
                    if (job.status != "active") {
                        Spacer(Modifier.height(6.dp))
                        StatusBanner(job.status)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryButton("Applicants", onClick = { onApplicants(job.id) }, icon = Icons.Outlined.Group, modifier = Modifier.weight(1f))
                        SecondaryButton("Edit", onClick = { onEdit(job.id) }, icon = Icons.Outlined.Edit)
                        SecondaryButton("", onClick = { confirmDelete = job }, icon = Icons.Outlined.Delete, color = KJ.Red, contentDescription = "Delete job")
                    }
                }
            }
        }
    }
    confirmDelete?.let { job ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            containerColor = KJ.Surface,
            title = { Text("Delete this job?") },
            text = { Text("\"${job.title}\" and its applications will be removed. This can't be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = null
                    scope.launch { runCatching { Repository.deleteJob(job.id) }; version++ }
                }) { Text("Delete", color = KJ.Red) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("Cancel") } },
        )
    }
}
