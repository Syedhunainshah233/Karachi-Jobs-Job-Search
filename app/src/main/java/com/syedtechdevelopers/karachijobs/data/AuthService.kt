package com.syedtechdevelopers.karachijobs.data

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.syedtechdevelopers.karachijobs.BuildConfig
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.Google
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.providers.builtin.IDToken
import kotlinx.serialization.json.JsonObject
import java.security.MessageDigest
import java.util.UUID

class CancelledException : Exception("Cancelled")

object AuthService {
    private val auth get() = Backend.client.auth

    suspend fun login(email: String, password: String) {
        auth.signInWith(Email) {
            this.email = email.trim()
            this.password = password
        }
        Session.refresh()
    }

    /** @return true when the user is signed in right away, false when they must confirm their email first. */
    suspend fun register(email: String, password: String, data: JsonObject): Boolean {
        auth.signUpWith(Email, redirectUrl = Backend.AUTH_REDIRECT) {
            this.email = email.trim()
            this.password = password
            this.data = data
        }
        val signedIn = auth.currentSessionOrNull() != null
        if (signedIn) Session.refresh()
        return signedIn
    }

    suspend fun resetPassword(email: String) {
        auth.resetPasswordForEmail(email.trim(), redirectUrl = Backend.AUTH_REDIRECT)
    }

    /** Google sign-in with Credential Manager, then exchange the Google ID token with Supabase. */
    suspend fun google(activityContext: Context) {
        val rawNonce = UUID.randomUUID().toString()
        val hashedNonce = MessageDigest.getInstance("SHA-256")
            .digest(rawNonce.toByteArray())
            .joinToString("") { "%02x".format(it) }

        val option = GetSignInWithGoogleOption.Builder(BuildConfig.GOOGLE_WEB_CLIENT_ID)
            .setNonce(hashedNonce)
            .build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()

        val result = try {
            CredentialManager.create(activityContext).getCredential(activityContext, request)
        } catch (e: GetCredentialCancellationException) {
            throw CancelledException()
        } catch (e: NoCredentialException) {
            throw Exception("No Google account found on this phone. Add one in Settings, or use email.")
        }
        val credential = result.credential
        if (credential !is CustomCredential ||
            credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            throw Exception("Google sign-in failed. Please try again.")
        }
        val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
        auth.signInWith(IDToken) {
            idToken = token
            provider = Google
            nonce = rawNonce
        }
        Session.refresh()
    }

    suspend fun logout() {
        runCatching { auth.signOut() }
    }

    /** Turns server errors into short messages people understand. */
    fun friendly(e: Throwable): String {
        val msg = e.message ?: ""
        val m = msg.lowercase()
        return when {
            "job_limit" in m -> "You can have at most ${Repository.MAX_ACTIVE_JOBS} active jobs. Delete an old job to post a new one."
            "invalid login credentials" in m -> "Email or password is wrong."
            "email not confirmed" in m -> "Please confirm your email first. Check your inbox (and spam folder)."
            "already registered" in m || "already been registered" in m -> "This email already has an account. Please log in."
            "password should be" in m || "weak" in m -> "Password must be at least 6 characters."
            "rate limit" in m || "security purposes" in m -> "Too many tries. Please wait a minute and try again."
            "unable to resolve host" in m || "failed to connect" in m || "timeout" in m || "network" in m ->
                "No internet connection. Please check and try again."
            msg.isBlank() -> "Something went wrong. Please try again."
            else -> msg.lineSequence().first().take(140)
        }
    }
}
