package com.syedtechdevelopers.karachijobs.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MarkEmailRead
import androidx.compose.material.icons.outlined.PersonSearch
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.syedtechdevelopers.karachijobs.ads.Ads
import com.syedtechdevelopers.karachijobs.data.AuthService
import com.syedtechdevelopers.karachijobs.data.CancelledException
import com.syedtechdevelopers.karachijobs.data.Profile
import com.syedtechdevelopers.karachijobs.data.Session
import com.syedtechdevelopers.karachijobs.ui.components.AppLogo
import com.syedtechdevelopers.karachijobs.ui.components.KjTextField
import com.syedtechdevelopers.karachijobs.ui.components.PrimaryButton
import com.syedtechdevelopers.karachijobs.ui.components.SecondaryButton
import com.syedtechdevelopers.karachijobs.ui.components.SelectChip
import com.syedtechdevelopers.karachijobs.ui.theme.KJ
import com.syedtechdevelopers.karachijobs.util.CV_MIME_TYPES
import com.syedtechdevelopers.karachijobs.util.LOGO_MIME_TYPES
import com.syedtechdevelopers.karachijobs.util.PickResult
import com.syedtechdevelopers.karachijobs.util.PickedFile
import com.syedtechdevelopers.karachijobs.util.isEmail
import com.syedtechdevelopers.karachijobs.util.isPhone
import com.syedtechdevelopers.karachijobs.util.readPicked
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

enum class AuthMode { Login, Register, Forgot }

val EXPERIENCE_LEVELS = listOf("Fresher", "1-2 years", "3-5 years", "5+ years")
val JOB_FIELDS = listOf(
    "Sales & Marketing", "IT & Software", "Accounts & Finance", "Customer Service",
    "Teaching", "Admin & Office", "Engineering", "Healthcare", "Driver & Delivery", "Other",
)

fun Context.findActivity(): Activity? {
    var c = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

/** Login / register popup. Opens over the current screen so the user returns to the same job afterwards. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthSheet(
    onDismiss: () -> Unit,
    onSignedIn: () -> Unit,
    reason: String? = null,
    start: AuthMode = AuthMode.Login,
) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        containerColor = KJ.Surface,
        dragHandle = null,
    ) {
        AuthContent(
            reason = reason,
            start = start,
            onClose = onDismiss,
            onSignedIn = onSignedIn,
            modifier = Modifier.navigationBarsPadding().imePadding(),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AuthContent(
    reason: String?,
    start: AuthMode,
    onClose: () -> Unit,
    onSignedIn: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var mode by remember { mutableStateOf(start) }
    var role by remember { mutableStateOf<String?>(null) }
    var confirmEmailFor by remember { mutableStateOf<String?>(null) }

    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (mode != AuthMode.Login && confirmEmailFor == null) {
                IconButton(onClick = {
                    if (mode == AuthMode.Register && role != null) role = null else mode = AuthMode.Login
                }) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") }
            } else {
                Spacer(Modifier.width(48.dp))
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onClose) { Text("Close", color = KJ.Text2) }
        }
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = KJ.s24)
                .padding(bottom = KJ.s24),
        ) {
            val target = when {
                confirmEmailFor != null -> "confirm"
                mode == AuthMode.Login -> "login"
                mode == AuthMode.Forgot -> "forgot"
                role == null -> "role"
                else -> "register"
            }
            AnimatedContent(target, label = "auth") { screen ->
                when (screen) {
                    "confirm" -> ConfirmEmail(confirmEmailFor ?: "") {
                        confirmEmailFor = null
                        mode = AuthMode.Login
                    }
                    "login" -> LoginForm(
                        reason = reason,
                        onSignedIn = onSignedIn,
                        onRegister = { mode = AuthMode.Register },
                        onForgot = { mode = AuthMode.Forgot },
                    )
                    "forgot" -> ForgotForm(onDone = { mode = AuthMode.Login })
                    "role" -> RoleChoice(onPick = { role = it }, onLogin = { mode = AuthMode.Login })
                    else -> RegisterForm(
                        role = role ?: Profile.ROLE_SEEKER,
                        onSignedIn = onSignedIn,
                        onNeedsConfirm = { confirmEmailFor = it },
                    )
                }
            }
        }
    }
}

@Composable
private fun Header(title: String, subtitle: String) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        AppLogo(56.dp)
        Spacer(Modifier.height(KJ.s16))
        Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = KJ.Text2, textAlign = TextAlign.Center)
        Spacer(Modifier.height(KJ.s24))
    }
}

@Composable
private fun ErrorText(error: String?) {
    if (error != null) {
        Text(
            error,
            color = KJ.Red,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = KJ.s12)
                .clip(KJ.field)
                .background(KJ.RedSoft)
                .padding(KJ.s12),
        )
    }
}

@Composable
private fun GoogleButton(onSignedIn: () -> Unit, onError: (String?) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    SecondaryButton(
        text = if (busy) "Connecting..." else "Continue with Google",
        icon = Icons.Outlined.Email,
        enabled = !busy,
        modifier = Modifier.fillMaxWidth(),
        onClick = {
            busy = true
            onError(null)
            Ads.skipNextAppOpen = true
            scope.launch {
                runCatching { AuthService.google(context.findActivity() ?: context) }
                    .onSuccess { onSignedIn() }
                    .onFailure { if (it !is CancelledException) onError(AuthService.friendly(it)) }
                busy = false
            }
        },
    )
}

@Composable
private fun OrDivider() {
    Row(Modifier.fillMaxWidth().padding(vertical = KJ.s16), verticalAlignment = Alignment.CenterVertically) {
        HorizontalDivider(Modifier.weight(1f), color = KJ.Line)
        Text("  or  ", color = KJ.Text3, style = MaterialTheme.typography.bodySmall)
        HorizontalDivider(Modifier.weight(1f), color = KJ.Line)
    }
}

@Composable
private fun LoginForm(reason: String?, onSignedIn: () -> Unit, onRegister: () -> Unit, onForgot: () -> Unit) {
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Column {
        Header("Welcome back", reason ?: "Log in to apply, save jobs and track your applications.")
        GoogleButton(onSignedIn) { error = it }
        OrDivider()
        KjTextField(email, { email = it }, "Email", keyboardType = KeyboardType.Email, leading = Icons.Outlined.Email)
        Spacer(Modifier.height(KJ.s12))
        KjTextField(password, { password = it }, "Password", password = true, imeAction = ImeAction.Done, leading = Icons.Outlined.Lock)
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
            TextButton(onClick = onForgot) { Text("Forgot password?", color = KJ.Brand) }
        }
        ErrorText(error)
        Spacer(Modifier.height(KJ.s8))
        PrimaryButton(
            "Log in",
            loading = busy,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                error = when {
                    !email.isEmail() -> "Please enter a valid email."
                    password.length < 6 -> "Password must be at least 6 characters."
                    else -> null
                }
                if (error != null) return@PrimaryButton
                busy = true
                scope.launch {
                    runCatching { AuthService.login(email, password) }
                        .onSuccess { onSignedIn() }
                        .onFailure { error = AuthService.friendly(it) }
                    busy = false
                }
            },
        )
        Spacer(Modifier.height(KJ.s16))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Text("New to Karachi Jobs?", color = KJ.Text2, style = MaterialTheme.typography.bodyMedium)
            TextButton(onClick = onRegister) { Text("Create account", color = KJ.Brand, fontWeight = FontWeight.SemiBold) }
        }
    }
}

@Composable
private fun ForgotForm(onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var sent by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    Column {
        Header("Reset password", if (sent) "Check your email for a link to set a new password." else "Enter your email and we'll send you a reset link.")
        if (!sent) {
            KjTextField(email, { email = it }, "Email", keyboardType = KeyboardType.Email, imeAction = ImeAction.Done, leading = Icons.Outlined.Email)
            ErrorText(error)
            Spacer(Modifier.height(KJ.s16))
            PrimaryButton("Send reset link", loading = busy, modifier = Modifier.fillMaxWidth(), onClick = {
                if (!email.isEmail()) {
                    error = "Please enter a valid email."
                    return@PrimaryButton
                }
                busy = true
                error = null
                scope.launch {
                    runCatching { AuthService.resetPassword(email) }
                        .onSuccess { sent = true }
                        .onFailure { error = AuthService.friendly(it) }
                    busy = false
                }
            })
        } else {
            PrimaryButton("Back to log in", onClick = onDone, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun RoleChoice(onPick: (String) -> Unit, onLogin: () -> Unit) {
    Column {
        Header("Create your account", "How will you use Karachi Jobs?")
        RoleCard(Icons.Outlined.PersonSearch, "I'm looking for a job", "Find jobs, upload your CV and apply in one tap.") { onPick(Profile.ROLE_SEEKER) }
        Spacer(Modifier.height(KJ.s12))
        RoleCard(Icons.Outlined.Apartment, "I'm hiring (Company)", "Post jobs for free and receive applications.") { onPick(Profile.ROLE_COMPANY) }
        Spacer(Modifier.height(KJ.s16))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Text("Already have an account?", color = KJ.Text2, style = MaterialTheme.typography.bodyMedium)
            TextButton(onClick = onLogin) { Text("Log in", color = KJ.Brand, fontWeight = FontWeight.SemiBold) }
        }
    }
}

@Composable
fun RoleCard(icon: ImageVector, title: String, text: String, onClick: () -> Unit) {
    com.syedtechdevelopers.karachijobs.ui.components.Card(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).clip(CircleShape).background(KJ.BrandSoft), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = KJ.Brand)
            }
            Spacer(Modifier.width(KJ.s16))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(2.dp))
                Text(text, style = MaterialTheme.typography.bodySmall, color = KJ.Text2)
            }
        }
    }
}

/** Picker row used for CV and logo. */
@Composable
fun FilePickRow(
    label: String,
    hint: String,
    file: String?,
    image: Boolean,
    onPicked: (PickedFile) -> Unit,
    onError: (String) -> Unit,
) {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            when (val r = readPicked(context, uri, if (image) LOGO_MIME_TYPES else CV_MIME_TYPES)) {
                is PickResult.Ok -> onPicked(r.file)
                is PickResult.Error -> onError(r.message)
            }
        }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(KJ.field)
            .border(1.dp, if (file != null) KJ.Green else KJ.Line, KJ.field)
            .background(if (file != null) KJ.GreenSoft else KJ.Surface)
            .clickable {
                Ads.skipNextAppOpen = true
                launcher.launch(if (image) LOGO_MIME_TYPES else CV_MIME_TYPES)
            }
            .heightIn(min = 64.dp)
            .padding(horizontal = KJ.s16, vertical = KJ.s12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            if (file != null) Icons.Outlined.CheckCircle else if (image) Icons.Outlined.Image else Icons.Outlined.AttachFile,
            null,
            tint = if (file != null) KJ.Green else KJ.Brand,
        )
        Spacer(Modifier.width(KJ.s12))
        Column(Modifier.weight(1f)) {
            Text(file ?: label, style = MaterialTheme.typography.titleSmall, maxLines = 1)
            Text(if (file != null) "Tap to change" else hint, style = MaterialTheme.typography.bodySmall, color = KJ.Text2)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RegisterForm(role: String, onSignedIn: () -> Unit, onNeedsConfirm: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    val company = role == Profile.ROLE_COMPANY
    var name by remember { mutableStateOf("") }
    var contact by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("Karachi") }
    var field by remember { mutableStateOf<String?>(null) }
    var experience by remember { mutableStateOf<String?>(null) }
    var website by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var file by remember { mutableStateOf<PickedFile?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Column {
        Header(
            if (company) "Company account" else "Job seeker account",
            if (company) "Post jobs and hire in Karachi." else "Create your profile and apply faster.",
        )
        GoogleButton(onSignedIn) { error = it }
        OrDivider()

        val gap = Modifier.height(KJ.s12)
        if (company) {
            KjTextField(name, { name = it }, "Company name")
            Spacer(gap)
            KjTextField(contact, { contact = it }, "Contact person")
        } else {
            KjTextField(name, { name = it }, "Full name")
        }
        Spacer(gap)
        KjTextField(email, { email = it }, "Email", keyboardType = KeyboardType.Email)
        Spacer(gap)
        KjTextField(phone, { phone = it }, "Phone number", placeholder = "03XX XXXXXXX", keyboardType = KeyboardType.Phone)
        Spacer(gap)
        KjTextField(password, { password = it }, "Password (min 6 characters)", password = true)
        Spacer(gap)
        if (company) {
            KjTextField(website, { website = it }, "Website (optional)", keyboardType = KeyboardType.Uri)
            Spacer(gap)
            KjTextField(address, { address = it }, "Office address", singleLine = false, minLines = 2)
            Spacer(gap)
            FilePickRow("Company logo (optional)", "PNG or JPG, max 2 MB", file?.name, image = true, onPicked = { file = it; error = null }, onError = { error = it })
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
            FilePickRow("Upload CV", "PDF, Word, PNG or JPG, max 2 MB", file?.name, image = false, onPicked = { file = it; error = null }, onError = { error = it })
        }

        ErrorText(error)
        Spacer(Modifier.height(KJ.s16))
        Text(
            "By creating an account you agree to our Terms and Privacy Policy.",
            style = MaterialTheme.typography.bodySmall,
            color = KJ.Text3,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(KJ.s12))
        PrimaryButton("Create account", loading = busy, modifier = Modifier.fillMaxWidth(), onClick = {
            error = when {
                name.isBlank() -> if (company) "Please enter the company name." else "Please enter your name."
                company && contact.isBlank() -> "Please enter a contact person."
                !email.isEmail() -> "Please enter a valid email."
                !phone.isPhone() -> "Please enter a valid phone number."
                password.length < 6 -> "Password must be at least 6 characters."
                company && address.isBlank() -> "Please enter the office address."
                !company && city.isBlank() -> "Please enter your city."
                else -> null
            }
            if (error != null) return@PrimaryButton
            busy = true
            val data = buildJsonObject {
                put("role", role)
                put("phone", phone.trim())
                if (company) {
                    put("company_name", name.trim())
                    put("full_name", contact.trim())
                    put("contact_person", contact.trim())
                    put("website", website.trim())
                    put("address", address.trim())
                } else {
                    put("full_name", name.trim())
                    put("city", city.trim())
                    field?.let { put("field", it) }
                    experience?.let { put("experience", it) }
                }
            }
            scope.launch {
                runCatching {
                    // Keep the file; it is uploaded as soon as the user is signed in
                    file?.let { Session.keepPending(if (company) "logo" else "cv", it) }
                    AuthService.register(email, password, data)
                }.onSuccess { signedIn ->
                    if (signedIn) onSignedIn() else onNeedsConfirm(email.trim())
                }.onFailure { error = AuthService.friendly(it) }
                busy = false
            }
        })
    }
}

@Composable
private fun ConfirmEmail(email: String, onLogin: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = KJ.s16), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(72.dp).clip(CircleShape).background(KJ.GreenSoft), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.MarkEmailRead, null, tint = KJ.Green, modifier = Modifier.size(36.dp))
        }
        Spacer(Modifier.height(KJ.s16))
        Text("Confirm your email", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(KJ.s8))
        Text(
            "We sent a link to $email. Open it to activate your account, then log in here. Check the spam folder too.",
            style = MaterialTheme.typography.bodyMedium,
            color = KJ.Text2,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(KJ.s24))
        PrimaryButton("I've confirmed, log in", onClick = onLogin, modifier = Modifier.fillMaxWidth())
    }
}
