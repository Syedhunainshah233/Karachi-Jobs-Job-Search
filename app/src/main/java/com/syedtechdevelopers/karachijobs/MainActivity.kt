package com.syedtechdevelopers.karachijobs

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Work
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.syedtechdevelopers.karachijobs.data.Session
import com.syedtechdevelopers.karachijobs.ui.screens.AdminScreen
import com.syedtechdevelopers.karachijobs.ui.screens.ApplicantsScreen
import com.syedtechdevelopers.karachijobs.ui.screens.ApplicationsScreen
import com.syedtechdevelopers.karachijobs.ui.screens.AuthMode
import com.syedtechdevelopers.karachijobs.ui.screens.AuthSheet
import com.syedtechdevelopers.karachijobs.ui.screens.EditProfileScreen
import com.syedtechdevelopers.karachijobs.ui.screens.HomeScreen
import com.syedtechdevelopers.karachijobs.ui.screens.JobDetailScreen
import com.syedtechdevelopers.karachijobs.ui.screens.MyJobsScreen
import com.syedtechdevelopers.karachijobs.ui.screens.PostJobScreen
import com.syedtechdevelopers.karachijobs.ui.screens.ProfileScreen
import com.syedtechdevelopers.karachijobs.ui.screens.SavedScreen
import com.syedtechdevelopers.karachijobs.ui.theme.KJ
import com.syedtechdevelopers.karachijobs.ui.theme.KarachiJobsTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        // Keep the splash only until the saved login is read (normally a few ms)
        splash.setKeepOnScreenCondition { !Session.ready.value }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(KJ.Surface.toArgb(), KJ.Surface.toArgb()),
            navigationBarStyle = SystemBarStyle.light(KJ.Surface.toArgb(), KJ.Surface.toArgb()),
        )
        setContent {
            KarachiJobsTheme { KarachiJobsRoot() }
        }
    }
}

private data class Tab(val route: String, val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector, val selectedIcon: androidx.compose.ui.graphics.vector.ImageVector)

/** A pending login request: why we ask, and what to do once the user is signed in. */
private class LoginRequest(val reason: String?, val mode: AuthMode, val then: (() -> Unit)?)

@Composable
fun KarachiJobsRoot() {
    val nav = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    val profile by Session.profile.collectAsState()
    val signedIn by Session.signedIn.collectAsState()
    var login by remember { mutableStateOf<LoginRequest?>(null) }

    val requireLogin: (String, () -> Unit) -> Unit = { reason, then -> login = LoginRequest(reason, AuthMode.Login, then) }
    val openLogin = { login = LoginRequest(null, AuthMode.Login, null) }
    val openRegister = { login = LoginRequest(null, AuthMode.Register, null) }
    val openJob: (Long) -> Unit = { nav.navigate("job/$it") }

    val company = profile?.isCompany == true
    val tabs = listOf(
        Tab("home", "Jobs", Icons.Outlined.Search, Icons.Filled.Search),
        if (company) Tab("activity", "My jobs", Icons.Outlined.WorkOutline, Icons.Filled.Work)
        else Tab("activity", "Applied", Icons.Outlined.Send, Icons.Filled.Send),
        Tab("saved", "Saved", Icons.Outlined.BookmarkBorder, Icons.Filled.Bookmark),
        Tab("profile", "Profile", Icons.Outlined.Person, Icons.Filled.Person),
    )
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val showTabs = tabs.any { it.route == route }

    // Signed in with Google but no role yet: finish the profile first
    if (signedIn && profile != null && profile?.role == null) {
        Box(Modifier.fillMaxSize()) {
            EditProfileScreen(snackbar, onBack = null, firstTime = true)
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
        }
        return
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            NavHost(nav, startDestination = "home", modifier = Modifier.weight(1f)) {
                composable("home") { HomeScreen(onOpenJob = openJob, requireLogin = requireLogin) }
                composable("activity") {
                    if (company) {
                        MyJobsScreen(
                            onOpenJob = openJob,
                            onPost = { nav.navigate("post") },
                            onEdit = { nav.navigate("post?id=$it") },
                            onApplicants = { nav.navigate("applicants/$it") },
                        )
                    } else {
                        ApplicationsScreen(onOpenJob = openJob, onLogin = openLogin)
                    }
                }
                composable("saved") { SavedScreen(onOpenJob = openJob, onLogin = openLogin) }
                composable("profile") {
                    ProfileScreen(
                        snackbar = snackbar,
                        onLogin = openLogin,
                        onRegister = openRegister,
                        onEdit = { nav.navigate("edit_profile") },
                        onAdmin = { nav.navigate("admin") },
                    )
                }
                composable("job/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry ->
                    JobDetailScreen(
                        jobId = entry.arguments?.getLong("id") ?: 0L,
                        snackbar = snackbar,
                        onBack = { nav.popBackStack() },
                        requireLogin = requireLogin,
                    )
                }
                composable(
                    "post?id={id}",
                    arguments = listOf(navArgument("id") { type = NavType.LongType; defaultValue = -1L }),
                ) { entry ->
                    val id = entry.arguments?.getLong("id")?.takeIf { it > 0 }
                    PostJobScreen(id, snackbar, onDone = { nav.popBackStack() }, onBack = { nav.popBackStack() })
                }
                composable("applicants/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry ->
                    ApplicantsScreen(entry.arguments?.getLong("id") ?: 0L, snackbar, onBack = { nav.popBackStack() })
                }
                composable("edit_profile") { EditProfileScreen(snackbar, onBack = { nav.popBackStack() }) }
                composable("admin") { AdminScreen(snackbar, onOpenJob = openJob, onBack = { nav.popBackStack() }) }
            }
            if (showTabs) {
                HorizontalDivider(color = KJ.Line)
                NavigationBar(containerColor = KJ.Surface, tonalElevation = 0.dp) {
                    tabs.forEach { tab ->
                        val selected = route == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                if (!selected) {
                                    nav.navigate(tab.route) {
                                        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            icon = { Icon(if (selected) tab.selectedIcon else tab.icon, null) },
                            label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = KJ.Brand,
                                selectedTextColor = KJ.Brand,
                                indicatorColor = KJ.BrandSoft,
                                unselectedIconColor = KJ.Text2,
                                unselectedTextColor = KJ.Text2,
                            ),
                        )
                    }
                }
            }
        }
        SnackbarHost(
            snackbar,
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = if (showTabs) 80.dp else 72.dp),
        ) { Snackbar(it, containerColor = KJ.Navy, contentColor = KJ.Surface) }
    }

    login?.let { req ->
        AuthSheet(
            reason = req.reason,
            start = req.mode,
            onDismiss = { login = null },
            onSignedIn = {
                login = null
                req.then?.invoke()
            },
        )
    }
}
