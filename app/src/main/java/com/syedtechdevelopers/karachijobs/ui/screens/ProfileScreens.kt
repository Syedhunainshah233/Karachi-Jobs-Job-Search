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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.PersonSearch
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.syedtechdevelopers.karachijobs.BuildConfig
import com.syedtechdevelopers.karachijobs.data.AuthService
import com.syedtechdevelopers.karachijobs.data.Backend
import com.syedtechdevelopers.karachijobs.data.Profile
import com.syedtechdevelopers.karachijobs.data.Repository
import com.syedtechdevelopers.karachijobs.data.Session
import com.syedtechdevelopers.karachijobs.ui.components.AppLogo
import com.syedtechdevelopers.karachijobs.ui.components.CompanyLogo
import com.syedtechdevelopers.karachijobs.ui.components.KjTextField
import com.syedtechdevelopers.karachijobs.ui.components.PrimaryButton
import com.syedtechdevelopers.karachijobs.ui.components.SecondaryButton
import com.syedtechdevelopers.karachijobs.ui.components.SelectChip
import com.syedtechdevelopers.karachijobs.ui.components.Tag
import com.syedtechdevelopers.karachijobs.ui.theme.KJ
import com.syedtechdevelopers.karachijobs.util.isPhone
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

fun openUrl(context: android.content.Context, url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
}

@Composable
fun ProfileScreen(
    snackbar: SnackbarHostState,
    onLogin: () -> Unit,
    onRegister: () -> Unit,
    onEdit: () -> Unit,
    onAdmin: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val signedIn by Session.signedIn.collectAsState()
    val profile by Session.profile.collectAsState()
    var confirmLogout by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(KJ.Bg).verticalScroll(rememberScrollState())) {
        Column(
            Modifier.fillMaxWidth().background(KJ.Surface).statusBarsPadding().padding(KJ.s24),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val p = profile
            if (!signedIn || p == null) {
                AppLogo(72.dp)
                Spacer(Modifier.height(KJ.s16))
                Text("Find your next job in Karachi", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Create a free account to apply, save jobs and get hired. Companies can post jobs for free.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = KJ.Text2,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(KJ.s20))
                PrimaryButton("Create account", onClick = onRegister, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(KJ.s12))
                SecondaryButton("Log in", onClick = onLogin, modifier = Modifier.fillMaxWidth())
            } else {
                CompanyLogo(p.displayName, p.logoUrl, 72.dp)
                Spacer(Modifier.height(KJ.s12))
                Text(p.displayName, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                p.email?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = KJ.Text2) }
                Spacer(Modifier.height(KJ.s8))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (p.isCompany) Tag("Company", color = KJ.Navy, background = KJ.BrandSoft, icon = Icons.Outlined.Apartment)
                    if (p.isSeeker) Tag("Job seeker", color = KJ.Navy, background = KJ.BrandSoft, icon = Icons.Outlined.PersonSearch)
                    if (p.isAdmin) Tag("Admin", color = KJ.Amber, background = KJ.AmberSoft)
                }
            }
        }
        HorizontalDivider(color = KJ.Line)
        Spacer(Modifier.height(KJ.s16))

        val p = profile
        if (signedIn && p != null) {
            MenuGroup {
                MenuRow(Icons.Outlined.Edit, "Edit profile", onClick = onEdit)
                if (p.isSeeker) {
                    MenuRow(
                        Icons.Outlined.Description,
                        "My CV",
                        subtitle = p.cvName ?: if (p.cvPath == null) "Not uploaded yet" else "Uploaded",
                        onClick = {
                            val path = p.cvPath
                            if (path == null) onEdit()
                            else scope.launch {
                                runCatching { Repository.cvLink(path) }
                                    .onSuccess { openUrl(context, it) }
                                    .onFailure { snackbar.showSnackbar(AuthService.friendly(it)) }
                            }
                        },
                    )
                }
                if (p.isAdmin) MenuRow(Icons.Outlined.AdminPanelSettings, "Reported jobs (admin)", onClick = onAdmin)
            }
            Spacer(Modifier.height(KJ.s16))
        }

        MenuGroup {
            MenuRow(Icons.Outlined.PrivacyTip, "Privacy policy") { openUrl(context, Backend.PRIVACY_URL) }
            MenuRow(Icons.Outlined.Gavel, "Terms of service") { openUrl(context, Backend.TERMS_URL) }
        }

        if (signedIn) {
            Spacer(Modifier.height(KJ.s16))
            MenuGroup {
                MenuRow(Icons.AutoMirrored.Outlined.Logout, "Log out", tint = KJ.Text) { confirmLogout = true }
                MenuRow(Icons.Outlined.DeleteForever, "Delete account", tint = KJ.Red) { confirmDelete = true }
            }
        }
        Spacer(Modifier.height(KJ.s24))
        Text(
            "Karachi Jobs v${BuildConfig.VERSION_NAME} · SyedTechdevelopers",
            style = MaterialTheme.typography.bodySmall,
            color = KJ.Text3,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(KJ.s24))
    }

    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            containerColor = KJ.Surface,
            title = { Text("Log out?") },
            confirmButton = {
                TextButton(onClick = {
                    confirmLogout = false
                    scope.launch { AuthService.logout() }
                }) { Text("Log out") }
            },
            dismissButton = { TextButton(onClick = { confirmLogout = false }) { Text("Cancel") } },
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { if (!deleting) confirmDelete = false },
            containerColor = KJ.Surface,
            title = { Text("Delete your account?") },
            text = { Text("Your profile, CV, applications, saved jobs and job posts will be deleted for good.") },
            confirmButton = {
                TextButton(enabled = !deleting, onClick = {
                    deleting = true
                    scope.launch {
                        runCatching { Repository.deleteAccount() }
                            .onSuccess { snackbar.showSnackbar("Your account was deleted") }
                            .onFailure { snackbar.showSnackbar(AuthService.friendly(it)) }
                        deleting = false
                        confirmDelete = false
                    }
                }) { Text(if (deleting) "Deleting..." else "Delete", color = KJ.Red) }
            },
            dismissButton = { TextButton(enabled = !deleting, onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun MenuGroup(content: @Composable () -> Unit) {
    Column(
        Modifier
            .padding(horizontal = KJ.screen)
            .fillMaxWidth()
            .clip(KJ.card)
            .background(KJ.Surface),
    ) { content() }
}

@Composable
private fun MenuRow(icon: ImageVector, title: String, subtitle: String? = null, tint: Color = KJ.Navy, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = KJ.s16, vertical = KJ.s12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(KJ.s16))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = if (tint == KJ.Red) KJ.Red else KJ.Text)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = KJ.Text2)
        }
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = KJ.Text3)
    }
}

/** Edit profile, also used to finish the profile after Google sign-in (choose role first). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditProfileScreen(snackbar: SnackbarHostState, onBack: (() -> Unit)?, firstTime: Boolean = false) {
    val scope = rememberCoroutineScope()
    val profile by Session.profile.collectAsState()
    val p = profile ?: return
    var role by remember { mutableStateOf(p.role) }
    var name by remember { mutableStateOf((if (p.isCompany) p.companyName else p.fullName) ?: "") }
    var contact by remember { mutableStateOf(p.contactPerson ?: p.fullName ?: "") }
    var phone by remember { mutableStateOf(p.phone ?: "") }
    var city by remember { mutableStateOf(p.city ?: "Karachi") }
    var field by remember { mutableStateOf(p.field) }
    var experience by remember { mutableStateOf(p.experience) }
    var website by remember { mutableStateOf(p.website ?: "") }
    var address by remember { mutableStateOf(p.address ?: "") }
    var busy by remember { mutableStateOf(false) }
    var uploading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize().background(KJ.Surface)) {
        TopBar(onBack = onBack, title = if (firstTime) "Finish your profile" else "Edit profile")
        HorizontalDivider(color = KJ.Line)
        Column(
            Modifier
                .weight(1f)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(KJ.screen),
        ) {
            if (p.role == null) {
                Text("How will you use Karachi Jobs?", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(KJ.s12))
                RoleCard(Icons.Outlined.PersonSearch, "I'm looking for a job" + if (role == Profile.ROLE_SEEKER) "  ✓" else "", "Find jobs and apply with your CV.") { role = Profile.ROLE_SEEKER }
                Spacer(Modifier.height(KJ.s12))
                RoleCard(Icons.Outlined.Apartment, "I'm hiring (Company)" + if (role == Profile.ROLE_COMPANY) "  ✓" else "", "Post jobs and receive applications.") { role = Profile.ROLE_COMPANY }
                Spacer(Modifier.height(KJ.s20))
            }
            val company = role == Profile.ROLE_COMPANY
            if (role != null) {
                val gap = Modifier.height(KJ.s12)
                if (company) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CompanyLogo(name, p.logoUrl, 56.dp)
                        Spacer(Modifier.width(KJ.s12))
                        Box(Modifier.weight(1f)) {
                            FilePickRow(if (uploading) "Uploading..." else "Company logo", "PNG or JPG, max 2 MB", null, image = true,
                                onPicked = { f ->
                                    uploading = true
                                    scope.launch {
                                        runCatching { Repository.uploadLogo(f.bytes, f.ext) }
                                            .onSuccess { Session.refresh() }
                                            .onFailure { error = AuthService.friendly(it) }
                                        uploading = false
                                    }
                                }, onError = { error = it })
                        }
                    }
                    Spacer(gap)
                    KjTextField(name, { name = it }, "Company name")
                    Spacer(gap)
                    KjTextField(contact, { contact = it }, "Contact person")
                } else {
                    KjTextField(name, { name = it }, "Full name")
                }
                Spacer(gap)
                KjTextField(phone, { phone = it }, "Phone number", keyboardType = KeyboardType.Phone)
                Spacer(gap)
                if (company) {
                    KjTextField(website, { website = it }, "Website (optional)", keyboardType = KeyboardType.Uri)
                    Spacer(gap)
                    KjTextField(address, { address = it }, "Office address", singleLine = false, minLines = 2)
                } else {
                    KjTextField(city, { city = it }, "City")
                    Spacer(Modifier.height(KJ.s16))
                    Text("Field", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(KJ.s8))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        JOB_FIELDS.forEach { f -> SelectChip(f, field == f) { field = f } }
                    }
                    Spacer(Modifier.height(KJ.s16))
                    Text("Experience", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(KJ.s8))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        EXPERIENCE_LEVELS.forEach { e -> SelectChip(e, experience == e) { experience = e } }
                    }
                    Spacer(Modifier.height(KJ.s16))
                    Text("CV", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(KJ.s8))
                    FilePickRow(
                        if (uploading) "Uploading..." else "Upload CV",
                        "PDF, Word, PNG or JPG, max 2 MB",
                        if (uploading) null else p.cvName,
                        image = false,
                        onPicked = { f ->
                            uploading = true
                            scope.launch {
                                runCatching { Repository.uploadCv(f.bytes, f.name, f.ext) }
                                    .onSuccess { Session.refresh() }
                                    .onFailure { error = AuthService.friendly(it) }
                                uploading = false
                            }
                        },
                        onError = { error = it },
                    )
                }
            }
            if (error != null) {
                Spacer(Modifier.height(KJ.s12))
                Text(error!!, color = KJ.Red, style = MaterialTheme.typography.bodyMedium)
            }
        }
        HorizontalDivider(color = KJ.Line)
        Box(Modifier.navigationBarsPadding().padding(horizontal = KJ.screen, vertical = KJ.s12)) {
            PrimaryButton("Save", loading = busy, enabled = role != null && !uploading, modifier = Modifier.fillMaxWidth(), onClick = {
                val company = role == Profile.ROLE_COMPANY
                error = when {
                    name.isBlank() -> if (company) "Please enter the company name." else "Please enter your name."
                    !phone.isPhone() -> "Please enter a valid phone number."
                    else -> null
                }
                if (error != null) return@PrimaryButton
                busy = true
                scope.launch {
                    runCatching {
                        Repository.updateProfile(buildJsonObject {
                            if (p.role == null) put("role", role)
                            put("phone", phone.trim())
                            if (company) {
                                put("company_name", name.trim())
                                put("contact_person", contact.trim())
                                put("full_name", contact.trim())
                                put("website", website.trim())
                                put("address", address.trim())
                            } else {
                                put("full_name", name.trim())
                                put("city", city.trim())
                                put("field", field)
                                put("experience", experience)
                            }
                        })
                        Session.refresh()
                    }.onSuccess {
                        snackbar.showSnackbar("Profile saved")
                        onBack?.invoke()
                    }.onFailure { error = AuthService.friendly(it) }
                    busy = false
                }
            })
        }
    }
}
