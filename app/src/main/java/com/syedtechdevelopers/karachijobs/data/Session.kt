package com.syedtechdevelopers.karachijobs.data

import android.content.Context
import com.syedtechdevelopers.karachijobs.util.PickedFile
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.status.SessionStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

/** App-wide login state: who is signed in, their profile, and which jobs they saved or applied to. */
object Session {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var appContext: Context

    private val _signedIn = MutableStateFlow(false)
    val signedIn: StateFlow<Boolean> = _signedIn.asStateFlow()

    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    private val _profile = MutableStateFlow<Profile?>(null)
    val profile: StateFlow<Profile?> = _profile.asStateFlow()

    private val _saved = MutableStateFlow<Set<Long>>(emptySet())
    val saved: StateFlow<Set<Long>> = _saved.asStateFlow()

    private val _applied = MutableStateFlow<Set<Long>>(emptySet())
    val applied: StateFlow<Set<Long>> = _applied.asStateFlow()

    fun start(context: Context) {
        appContext = context.applicationContext
        scope.launch {
            Backend.client.auth.sessionStatus.collect { status ->
                when (status) {
                    is SessionStatus.Authenticated -> {
                        val wasSignedIn = _signedIn.value
                        _signedIn.value = true
                        if (!wasSignedIn) refresh()
                    }
                    is SessionStatus.NotAuthenticated -> {
                        _signedIn.value = false
                        _profile.value = null
                        _saved.value = emptySet()
                        _applied.value = emptySet()
                    }
                    else -> Unit
                }
                if (status !is SessionStatus.Initializing) _ready.value = true
            }
        }
    }

    suspend fun refresh() {
        if (!_signedIn.value) return
        runCatching { Repository.myProfile() }.onSuccess { p ->
            _profile.value = p
            if (p != null) uploadPendingFiles(p)
        }
        runCatching { Repository.savedIds() }.onSuccess { _saved.value = it }
        runCatching { Repository.appliedIds() }.onSuccess { _applied.value = it }
    }

    fun refreshAsync() {
        scope.launch { refresh() }
    }

    fun setProfile(p: Profile?) {
        _profile.value = p
    }

    suspend fun toggleSave(jobId: Long) {
        val isSaved = jobId in _saved.value
        _saved.value = if (isSaved) _saved.value - jobId else _saved.value + jobId
        runCatching { if (isSaved) Repository.unsave(jobId) else Repository.save(jobId) }
            .onFailure {
                _saved.value = if (isSaved) _saved.value + jobId else _saved.value - jobId
                throw it
            }
    }

    fun markApplied(jobId: Long) {
        _applied.value = _applied.value + jobId
    }

    // ---- Files chosen during sign up, uploaded once the email is confirmed and the user logs in ----

    private fun pendingDir() = File(appContext.filesDir, "pending").apply { mkdirs() }

    fun keepPending(kind: String, file: PickedFile) {
        pendingDir().listFiles()?.filter { it.name.startsWith("$kind.") }?.forEach { it.delete() }
        File(pendingDir(), "$kind.${file.ext}").writeBytes(file.bytes)
        appContext.getSharedPreferences("pending", Context.MODE_PRIVATE).edit()
            .putString("${kind}_name", file.name).apply()
    }

    private suspend fun uploadPendingFiles(p: Profile) {
        val dir = pendingDir()
        val prefs = appContext.getSharedPreferences("pending", Context.MODE_PRIVATE)
        val files = dir.listFiles().orEmpty()
        if (files.isEmpty()) return
        var uploaded = false
        files.forEach { f ->
            val kind = f.name.substringBefore('.')
            val ext = f.extension
            runCatching {
                when (kind) {
                    "cv" -> if (p.isSeeker) Repository.uploadCv(f.readBytes(), prefs.getString("cv_name", null) ?: "CV.$ext", ext)
                    "logo" -> if (p.isCompany) Repository.uploadLogo(f.readBytes(), ext)
                }
                Unit
            }.onSuccess {
                f.delete()
                uploaded = true
            }
        }
        if (uploaded) runCatching { Repository.myProfile() }.getOrNull()?.let { _profile.value = it }
    }
}
