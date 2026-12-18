package com.babudivana.maya.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.babudivana.maya.core.MayaViewModel
import com.babudivana.maya.licensing.LicenseViewModel
import com.babudivana.maya.ui.components.MayaBackdrop
import com.babudivana.maya.ui.screens.AboutMayaScreen
import com.babudivana.maya.ui.screens.AccountSecurityScreen
import com.babudivana.maya.ui.screens.AdvancedSettingsBoardScreen
import com.babudivana.maya.ui.screens.AiBrainScreen
import com.babudivana.maya.ui.screens.AlwaysOnVoiceScreen
import com.babudivana.maya.ui.screens.AuthFlowContainer
import com.babudivana.maya.ui.screens.BackupRestoreBoardScreen
import com.babudivana.maya.ui.screens.ChatHistoryBoardScreen
import com.babudivana.maya.ui.screens.ChatScreen
import com.babudivana.maya.ui.screens.CustomizationBoardScreen
import com.babudivana.maya.ui.screens.DeviceControlScreen
import com.babudivana.maya.ui.screens.DeviceInfoBoardScreen
import com.babudivana.maya.ui.screens.HomeScreen
import com.babudivana.maya.ui.screens.LicenseActivationScreen
import com.babudivana.maya.ui.screens.LicenseHelpSupportScreen
import com.babudivana.maya.ui.screens.LicenseManagementDashboardScreen
import com.babudivana.maya.ui.screens.MayaPremiumHubScreen
import com.babudivana.maya.ui.screens.MemoryScreen
import com.babudivana.maya.ui.screens.MoreScreen
import com.babudivana.maya.ui.screens.MyLicenseDashboardScreen
import com.babudivana.maya.ui.screens.OwnerLicenseSetupScreen
import com.babudivana.maya.ui.screens.PermissionDashboardScreen
import com.babudivana.maya.ui.screens.PersonalInfoBoardScreen
import com.babudivana.maya.ui.screens.PreferencesBoardScreen
import com.babudivana.maya.ui.screens.ProfileDashboardScreen
import com.babudivana.maya.ui.screens.RecordingScreen
import com.babudivana.maya.ui.screens.SettingsScreen
import com.babudivana.maya.ui.screens.SplashScreen
import com.babudivana.maya.ui.screens.SubscriptionPlansScreen
import com.babudivana.maya.ui.screens.TasksScreen
import com.babudivana.maya.ui.screens.VoiceStudioScreen
import com.babudivana.maya.ui.theme.LocalMayaColors
import com.babudivana.maya.ui.theme.MayaTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

private data class BottomTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val MAIN_TABS = listOf(
    BottomTab(MayaRoutes.HOME, "Home", Icons.Default.Home, Icons.Outlined.Home),
    BottomTab(MayaRoutes.CHAT, "Chat", Icons.Default.ChatBubble, Icons.Outlined.ChatBubbleOutline),
    BottomTab(MayaRoutes.MEMORY, "Memory", Icons.Default.Psychology, Icons.Outlined.Psychology),
    BottomTab(MayaRoutes.PROFILE, "Profile", Icons.Default.Person, Icons.Outlined.Person),
    BottomTab(MayaRoutes.MORE, "More", Icons.Default.GridView, Icons.Outlined.GridView)
)

@Composable
fun MayaAppRoot(viewModel: MayaViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val banner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val pendingConfirmation by viewModel.pendingConfirmation.collectAsStateWithLifecycle()

    var showSplash by remember { mutableStateOf(true) }
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    // Observe FirebaseAuth state persistently across restarts, login, logout, and account deletion
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            val u = auth.currentUser
            currentUser = u
            viewModel.setAuthenticatedUser(u)
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    // Attempt silent auto sign-in once on startup when logged out
    LaunchedEffect(Unit) {
        if (Firebase.auth.currentUser == null) {
            viewModel.container.authManager.attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                scope = scope,
                onAuthSuccess = { user ->
                    currentUser = user
                    viewModel.setAuthenticatedUser(user)
                },
                onUnauthenticated = { /* Stay on Welcome/Login flow */ }
            )
        } else {
            viewModel.setAuthenticatedUser(Firebase.auth.currentUser)
        }
    }

    MayaTheme(variant = prefs.themeVariant) {
        val ext = LocalMayaColors.current

        Box(modifier = Modifier.fillMaxSize()) {
            val signedInUser = currentUser
            if (signedInUser == null) {
                // Auth Gate: Welcome -> Login / Sign Up -> Google Identity Credential Manager
                AuthFlowContainer(
                    authManager = viewModel.container.authManager,
                    onAuthenticated = { user ->
                        currentUser = user
                        viewModel.setAuthenticatedUser(user)
                    }
                )
            } else {
                key(signedInUser.uid) {
                    AuthenticatedMayaWorkspace(
                        viewModel = viewModel,
                        signedInUid = signedInUser.uid,
                        banner = banner,
                        pendingConfirmation = pendingConfirmation
                    )
                }
            }

            AnimatedVisibility(visible = showSplash, exit = fadeOut()) {
                SplashScreen(onFinished = { showSplash = false })
            }
        }
    }
}

@Composable
private fun AuthenticatedMayaWorkspace(
    viewModel: MayaViewModel,
    signedInUid: String,
    banner: String?,
    pendingConfirmation: com.babudivana.maya.core.PendingConfirmation?
) {
    val ext = LocalMayaColors.current
    val context = LocalContext.current
    val credentialManager = remember { CredentialManager.create(context) }
    val licenseViewModel: LicenseViewModel = viewModel(
        key = "license_$signedInUid",
        factory = LicenseViewModel.Factory(viewModel.container.licenseRepository, signedInUid)
    )
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val showBottomBar = currentRoute in MAIN_TABS.map { it.route }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(banner) {
        banner?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusBanner()
        }
    }

    val navigateToTab: (String) -> Unit = { route ->
        if (route in MAIN_TABS.map { it.route }) {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        } else {
            navController.navigate(route) { launchSingleTop = true }
        }
    }

    MayaBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (showBottomBar) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                        tonalElevation = 6.dp,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        MAIN_TABS.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ext.glowSecondary,
                                    selectedTextColor = ext.glowSecondary,
                                    indicatorColor = ext.glowPrimary.copy(alpha = 0.22f),
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("nav_tab_${tab.route}")
                            )
                        }
                    }
                }
            }
        ) { paddingValues ->
            NavHost(
                navController = navController,
                startDestination = MayaRoutes.HOME,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            ) {
                composable(MayaRoutes.HOME) {
                    HomeScreen(viewModel = viewModel, onNavigate = navigateToTab)
                }
                composable(MayaRoutes.CHAT) {
                    ChatScreen(viewModel = viewModel, onOpenTasks = { navigateToTab(MayaRoutes.TASKS) })
                }
                composable(MayaRoutes.MEMORY) {
                    MemoryScreen(
                        viewModel = viewModel,
                        onOpenBackup = { navigateToTab(MayaRoutes.BOARD_BACKUP) }
                    )
                }
                composable(MayaRoutes.PROFILE) {
                    ProfileDashboardScreen(viewModel = viewModel, onNavigate = navigateToTab)
                }
                composable(MayaRoutes.MORE) {
                    MoreScreen(onNavigate = navigateToTab)
                }
                composable(MayaRoutes.DEVICE_CONTROL) {
                    DeviceControlScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                }
                composable(MayaRoutes.RECORDING) {
                    RecordingScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                }
                composable(MayaRoutes.VOICE_STUDIO) {
                    VoiceStudioScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                }
                composable(MayaRoutes.AI_BRAIN) {
                    AiBrainScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                }
                composable(MayaRoutes.TASKS) {
                    TasksScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                }
                composable(MayaRoutes.SETTINGS) {
                    SettingsScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                        onNavigate = navigateToTab
                    )
                }
                composable(MayaRoutes.ABOUT) {
                    AboutMayaScreen(onBack = { navController.popBackStack() })
                }
                composable(MayaRoutes.ALWAYS_ON_VOICE) {
                    AlwaysOnVoiceScreen(
                        viewModel = viewModel,
                        licenseViewModel = licenseViewModel,
                        onBack = { navController.popBackStack() },
                        onNavigate = navigateToTab
                    )
                }
                composable(MayaRoutes.PERMISSION_DASHBOARD) {
                    PermissionDashboardScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() }
                    )
                }

                // Professional Premium License & Activation System
                composable(MayaRoutes.PREMIUM_HUB) {
                    MayaPremiumHubScreen(
                        licenseViewModel = licenseViewModel,
                        onBack = { navController.popBackStack() },
                        onNavigate = navigateToTab
                    )
                }
                composable(MayaRoutes.LICENSE_ACTIVATION) {
                    LicenseActivationScreen(
                        licenseViewModel = licenseViewModel,
                        onBack = { navController.popBackStack() },
                        onNavigate = navigateToTab
                    )
                }
                composable(MayaRoutes.OWNER_SETUP) {
                    OwnerLicenseSetupScreen(
                        licenseViewModel = licenseViewModel,
                        onBack = { navController.popBackStack() }
                    )
                }
                composable(MayaRoutes.SUBSCRIPTION_PLANS) {
                    SubscriptionPlansScreen(
                        licenseViewModel = licenseViewModel,
                        onBack = { navController.popBackStack() },
                        onNavigate = navigateToTab
                    )
                }
                composable(MayaRoutes.MY_LICENSE) {
                    MyLicenseDashboardScreen(
                        licenseViewModel = licenseViewModel,
                        onBack = { navController.popBackStack() },
                        onNavigate = navigateToTab
                    )
                }
                composable(MayaRoutes.OWNER_DASHBOARD) {
                    LicenseManagementDashboardScreen(
                        licenseViewModel = licenseViewModel,
                        onBack = { navController.popBackStack() }
                    )
                }
                composable(MayaRoutes.ACCOUNT_SECURITY) {
                    AccountSecurityScreen(
                        licenseViewModel = licenseViewModel,
                        onBack = { navController.popBackStack() },
                        onSignOut = { viewModel.signOut(credentialManager) }
                    )
                }
                composable(MayaRoutes.LICENSE_SUPPORT) {
                    LicenseHelpSupportScreen(
                        licenseViewModel = licenseViewModel,
                        onBack = { navController.popBackStack() }
                    )
                }

                // 10 Exact Profile Boards
                composable(MayaRoutes.BOARD_PERSONAL_INFO) {
                    PersonalInfoBoardScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                }
                composable(MayaRoutes.BOARD_PREFERENCES) {
                    PreferencesBoardScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                }
                composable(MayaRoutes.BOARD_MY_MEMORY) {
                    MemoryScreen(
                        viewModel = viewModel,
                        showBackButton = true,
                        onBack = { navController.popBackStack() },
                        onOpenBackup = { navigateToTab(MayaRoutes.BOARD_BACKUP) }
                    )
                }
                composable(MayaRoutes.BOARD_VOICE_PROFILE) {
                    VoiceStudioScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                }
                composable(MayaRoutes.BOARD_DEVICE_INFO) {
                    DeviceInfoBoardScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                }
                composable(MayaRoutes.BOARD_CHAT_HISTORY) {
                    ChatHistoryBoardScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                        onOpenChat = { navigateToTab(MayaRoutes.CHAT) }
                    )
                }
                composable(MayaRoutes.BOARD_MY_TASKS) {
                    TasksScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                }
                composable(MayaRoutes.BOARD_CUSTOMIZATION) {
                    CustomizationBoardScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                }
                composable(MayaRoutes.BOARD_ADVANCED) {
                    AdvancedSettingsBoardScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                        onNavigate = navigateToTab
                    )
                }
                composable(MayaRoutes.BOARD_BACKUP) {
                    BackupRestoreBoardScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                }
            }
        }
    }

    pendingConfirmation?.let { pending ->
        AlertDialog(
            onDismissRequest = { viewModel.cancelPendingTask() },
            title = { Text("Confirm Device Actions") },
            text = {
                val steps = pending.actions.joinToString("\n") { "• ${it.description.ifBlank { it.type }}" }
                Text("Maya wants to execute:\n\n$steps")
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.confirmPendingTask() },
                    colors = ButtonDefaults.buttonColors(containerColor = ext.glowPrimary)
                ) {
                    Text("Run & Verify", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.cancelPendingTask() }) {
                    Text("Cancel")
                }
            }
        )
    }
}
