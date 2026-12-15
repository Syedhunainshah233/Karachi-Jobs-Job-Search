package com.syedtechdevelopers.karachijobs.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.syedtechdevelopers.karachijobs.ads.AdIds
import com.syedtechdevelopers.karachijobs.ads.Ads
import com.syedtechdevelopers.karachijobs.ads.BannerAd
import com.syedtechdevelopers.karachijobs.ads.NativeAdCard
import com.syedtechdevelopers.karachijobs.data.AuthService
import com.syedtechdevelopers.karachijobs.data.Job
import com.syedtechdevelopers.karachijobs.data.Repository
import com.syedtechdevelopers.karachijobs.data.Session
import com.syedtechdevelopers.karachijobs.ui.components.AppLogo
import com.syedtechdevelopers.karachijobs.ui.components.EmptyState
import com.syedtechdevelopers.karachijobs.ui.components.JobCard
import com.syedtechdevelopers.karachijobs.ui.components.SelectChip
import com.syedtechdevelopers.karachijobs.ui.theme.KJ
import kotlinx.coroutines.Job as CoJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

val FILTERS = listOf("All", Repository.TYPE_DIRECT, "Government", "Full-time", "Part-time", "Remote", "Internship", "Contract")

data class FeedState(
    val query: String = "",
    val filter: String = "All",
    val jobs: List<Job> = emptyList(),
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val loadingMore: Boolean = false,
    val end: Boolean = false,
    val error: String? = null,
)

class HomeViewModel : ViewModel() {
    private val _state = MutableStateFlow(FeedState())
    val state: StateFlow<FeedState> = _state.asStateFlow()
    private var page = 0
    private var loadJob: CoJob? = null

    init {
        reload()
    }

    fun setQuery(q: String) {
        _state.update { it.copy(query = q) }
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            delay(350)
            load(reset = true)
        }
    }

    fun setFilter(f: String) {
        if (f == _state.value.filter) return
        _state.update { it.copy(filter = f) }
        reload()
    }

    fun reload(pull: Boolean = false) {
        loadJob?.cancel()
        if (pull) _state.update { it.copy(refreshing = true) }
        loadJob = viewModelScope.launch { load(reset = true) }
    }

    fun loadMore() {
        val s = _state.value
        if (s.loading || s.loadingMore || s.end || s.error != null) return
        loadJob = viewModelScope.launch { load(reset = false) }
    }

    private suspend fun load(reset: Boolean) {
        val s = _state.value
        val nextPage = if (reset) 0 else page + 1
        _state.update {
            if (reset) it.copy(loading = !it.refreshing, error = null) else it.copy(loadingMore = true)
        }
        val type = s.filter.takeIf { it != "All" }
        runCatching { Repository.jobs(s.query, type, nextPage) }
            .onSuccess { list ->
                page = nextPage
                _state.update {
                    it.copy(
                        jobs = if (reset) list else (it.jobs + list).distinctBy { j -> j.id },
                        loading = false,
                        refreshing = false,
                        loadingMore = false,
                        end = list.size < Repository.PAGE_SIZE,
                        error = null,
                    )
                }
            }
            .onFailure { e ->
                if (e is kotlinx.coroutines.CancellationException) throw e
                _state.update {
                    it.copy(loading = false, refreshing = false, loadingMore = false, error = AuthService.friendly(e))
                }
            }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(onOpenJob: (Long) -> Unit, requireLogin: (String, () -> Unit) -> Unit, vm: HomeViewModel = viewModel()) {
    val state by vm.state.collectAsState()
    val saved by Session.saved.collectAsState()
    val applied by Session.applied.collectAsState()
    val signedIn by Session.signedIn.collectAsState()
    val natives by Ads.natives.collectAsState()
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val nearEnd by remember {
        derivedStateOf {
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            last >= listState.layoutInfo.totalItemsCount - 4
        }
    }
    LaunchedEffect(nearEnd) { if (nearEnd) vm.loadMore() }
    LaunchedEffect(Unit) { Ads.loadNative() }

    fun toggleSave(job: Job) {
        val action = { scope.launch { runCatching { Session.toggleSave(job.id) } }; Unit }
        if (signedIn) action() else requireLogin("Log in to save jobs and see them on any phone.", action)
    }

    Column(Modifier.fillMaxSize().background(KJ.Bg)) {
        // Header + search
        Column(
            Modifier
                .fillMaxWidth()
                .background(KJ.Surface)
                .statusBarsPadding()
                .padding(horizontal = KJ.screen)
                .padding(top = KJ.s12, bottom = KJ.s12),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppLogo(32.dp)
                Spacer(Modifier.width(KJ.s8))
                Text("Karachi Jobs", style = MaterialTheme.typography.titleLarge, color = KJ.Navy)
            }
            Spacer(Modifier.height(KJ.s12))
            SearchBox(state.query, vm::setQuery)
        }
        LazyRow(
            Modifier.fillMaxWidth().background(KJ.Surface),
            contentPadding = PaddingValues(start = KJ.screen, end = KJ.screen, bottom = KJ.s12),
            horizontalArrangement = Arrangement.spacedBy(KJ.s8),
        ) {
            items(FILTERS) { f ->
                SelectChip(if (f == Repository.TYPE_DIRECT) "Easy apply" else f, state.filter == f) { vm.setFilter(f) }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(KJ.Line))

        PullToRefreshBox(
            isRefreshing = state.refreshing,
            onRefresh = { vm.reload(pull = true) },
            modifier = Modifier.weight(1f),
        ) {
            when {
                state.loading && state.jobs.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = KJ.Brand)
                }
                state.error != null && state.jobs.isEmpty() -> LazyColumn(Modifier.fillMaxSize()) {
                    item {
                        EmptyState(Icons.Outlined.CloudOff, "Couldn't load jobs", state.error ?: "", action = "Try again", onAction = { vm.reload() })
                    }
                }
                state.jobs.isEmpty() -> LazyColumn(Modifier.fillMaxSize()) {
                    item {
                        EmptyState(
                            Icons.Outlined.SearchOff,
                            "No jobs found",
                            if (state.query.isNotBlank() || state.filter != "All") "Try a different word or filter." else "New jobs are added every few hours. Pull down to refresh.",
                        )
                    }
                }
                else -> LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(KJ.screen),
                    verticalArrangement = Arrangement.spacedBy(KJ.s12),
                ) {
                    item(key = "header") {
                        Text(
                            if (state.query.isBlank()) "Latest jobs in Karachi" else "Results for \"${state.query.trim()}\"",
                            style = MaterialTheme.typography.titleSmall,
                            color = KJ.Text2,
                        )
                    }
                    state.jobs.forEachIndexed { index, job ->
                        item(key = job.id) {
                            JobCard(
                                job = job,
                                saved = job.id in saved,
                                applied = job.id in applied,
                                onClick = { onOpenJob(job.id) },
                                onToggleSave = { toggleSave(job) },
                            )
                        }
                        val slot = (index + 1) / AdIds.NATIVE_EVERY
                        if ((index + 1) % AdIds.NATIVE_EVERY == 0 && natives.isNotEmpty()) {
                            item(key = "ad-$index") { NativeAdCard(natives[(slot - 1) % natives.size]) }
                        }
                    }
                    if (state.loadingMore) {
                        item(key = "more") {
                            Box(Modifier.fillMaxWidth().padding(KJ.s16), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(Modifier.size(24.dp), color = KJ.Brand, strokeWidth = 2.dp)
                            }
                        }
                    }
                    if (state.end && state.jobs.size > 5) {
                        item(key = "end") {
                            Text(
                                "You're all caught up",
                                style = MaterialTheme.typography.bodySmall,
                                color = KJ.Text3,
                                modifier = Modifier.fillMaxWidth().padding(KJ.s16),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
        BannerAd()
    }
}

@Composable
private fun SearchBox(value: String, onChange: (String) -> Unit) {
    val focus = LocalFocusManager.current
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .background(KJ.Bg, KJ.field)
            .border(1.dp, KJ.Line, KJ.field)
            .padding(start = KJ.s12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Search, null, tint = KJ.Text2)
        Spacer(Modifier.width(KJ.s8))
        Box(Modifier.weight(1f).padding(vertical = 12.dp)) {
            if (value.isEmpty()) Text("Job title, company or keyword", color = KJ.Text3, style = MaterialTheme.typography.bodyLarge)
            BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = KJ.Text),
                cursorBrush = SolidColor(KJ.Brand),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (value.isNotEmpty()) {
            IconButton(onClick = { onChange("") }) { Icon(Icons.Outlined.Close, "Clear search", tint = KJ.Text2) }
        } else {
            Spacer(Modifier.width(KJ.s12))
        }
    }
}
