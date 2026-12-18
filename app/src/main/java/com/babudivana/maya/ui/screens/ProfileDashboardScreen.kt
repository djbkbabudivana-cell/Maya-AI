package com.babudivana.maya.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.SettingsApplications
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.babudivana.maya.core.MayaViewModel
import com.babudivana.maya.ui.components.MayaAvatarGlow
import com.babudivana.maya.ui.components.MayaGlassCard
import com.babudivana.maya.ui.components.MayaTopBar
import com.babudivana.maya.ui.components.PermanentDeveloperIdentityBlock
import com.babudivana.maya.ui.navigation.MayaRoutes
import com.babudivana.maya.ui.theme.LocalMayaColors

private data class ProfileBoard(
    val number: Int,
    val title: String,
    val subtitle: String,
    val route: String,
    val icon: ImageVector
)

@Composable
fun ProfileDashboardScreen(
    viewModel: MayaViewModel,
    onNavigate: (String) -> Unit
) {
    val context = LocalContext.current
    val credentialManager = remember { CredentialManager.create(context) }
    val ext = LocalMayaColors.current

    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val authUser by viewModel.authUser.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()

    var showLogoutConfirm by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val displayName = authUser?.displayName?.ifBlank { profile?.fullName.orEmpty() }
        ?.ifBlank { "Maya User" } ?: profile?.fullName?.ifBlank { "Maya User" } ?: "Maya User"
    val displayEmail = authUser?.email?.ifBlank { profile?.email.orEmpty() }.orEmpty()

    // Exactly 10 main Profile Boards as specified
    val boards = listOf(
        ProfileBoard(1, "Personal Information", displayName, MayaRoutes.BOARD_PERSONAL_INFO, Icons.Default.Person),
        ProfileBoard(2, "Preferences", "${prefs.language.displayName} • ${prefs.brainMode.label}", MayaRoutes.BOARD_PREFERENCES, Icons.Default.Tune),
        ProfileBoard(3, "My Memory", "${memories.size} personal memories stored", MayaRoutes.BOARD_MY_MEMORY, Icons.Default.Psychology),
        ProfileBoard(4, "Voice Profile", "Speed ${prefs.voiceSpeed}x • Pitch ${prefs.voicePitch}x", MayaRoutes.BOARD_VOICE_PROFILE, Icons.Default.RecordVoiceOver),
        ProfileBoard(5, "Device Information", "RAM, CPU, OS, Storage & Offline Tier", MayaRoutes.BOARD_DEVICE_INFO, Icons.Default.PhoneAndroid),
        ProfileBoard(6, "Chat History", "${conversations.size} saved conversations", MayaRoutes.BOARD_CHAT_HISTORY, Icons.Default.History),
        ProfileBoard(7, "My Tasks", "${tasks.size} verified task logs", MayaRoutes.BOARD_MY_TASKS, Icons.Default.TaskAlt),
        ProfileBoard(8, "Customization", "Theme: ${prefs.themeVariant.label} & Personality", MayaRoutes.BOARD_CUSTOMIZATION, Icons.Default.Palette),
        ProfileBoard(9, "Advanced Settings", "Router, Confirmations, Cache & Diagnostics", MayaRoutes.BOARD_ADVANCED, Icons.Default.SettingsApplications),
        ProfileBoard(10, "Backup & Restore", "SAF JSON export & restore vault", MayaRoutes.BOARD_BACKUP, Icons.Default.CloudSync)
    )

    Column(modifier = Modifier.fillMaxSize()) {
        MayaTopBar(title = "Profile Dashboard", subtitle = "Account Identity & 10 Smart Boards")

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Profile Identity Card + Permanent Read-Only Developer Identity & Made in India
            item {
                MayaGlassCard(borderColor = ext.glowSecondary.copy(alpha = 0.48f)) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!authUser?.photoUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = authUser?.photoUrl,
                                contentDescription = "User profile photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(84.dp)
                                    .clip(CircleShape)
                                    .border(
                                        width = 2.5.dp,
                                        brush = Brush.linearGradient(listOf(ext.glowPrimary, ext.glowSecondary)),
                                        shape = CircleShape
                                    )
                            )
                        } else {
                            MayaAvatarGlow(size = 82.dp, isActive = false)
                        }

                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (displayEmail.isNotBlank()) {
                            Text(
                                text = displayEmail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        HorizontalDivider(
                            color = ext.cardBorderSubtle,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )

                        // Permanent Read-Only Developer Identity & Made in India (NO EDIT BUTTON)
                        PermanentDeveloperIdentityBlock(showPrefix = true, compact = false)
                    }
                }
            }

            // 10 Exact Boards
            itemsIndexed(boards, key = { _, board -> board.route }) { _, board ->
                MayaGlassCard(
                    onClick = { onNavigate(board.route) },
                    modifier = Modifier.testTag("profile_board_${board.number}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = board.icon,
                            contentDescription = board.title,
                            tint = if (board.number % 2 == 0) ext.glowSecondary else ext.glowPrimary,
                            modifier = Modifier.size(26.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${board.number}. ${board.title}",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = board.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Open ${board.title}")
                    }
                }
            }

            // Session Controls: Logout & Account Deletion
            item {
                Spacer(Modifier.height(4.dp))
                MayaGlassCard(borderColor = ext.errorSoft.copy(alpha = 0.35f)) {
                    Text("Account Session", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { showLogoutConfirm = true },
                            modifier = Modifier.weight(1f).testTag("profile_logout_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("Logout")
                        }
                        Button(
                            onClick = { showDeleteConfirm = true },
                            colors = ButtonDefaults.buttonColors(containerColor = ext.errorSoft.copy(alpha = 0.2f)),
                            modifier = Modifier.weight(1f).testTag("profile_delete_account_btn")
                        ) {
                            Icon(Icons.Default.DeleteForever, contentDescription = null, tint = ext.errorSoft, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("Delete", color = ext.errorSoft)
                        }
                    }
                }
            }
        }
    }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            title = { Text("Logout from Maya AI?") },
            text = { Text("You will be signed out of your Google session and returned to the Login screen.") },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutConfirm = false
                        viewModel.signOut(credentialManager)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ext.glowPrimary)
                ) { Text("Logout", color = Color.White) }
            },
            dismissButton = { TextButton(onClick = { showLogoutConfirm = false }) { Text("Cancel") } }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Account Permanently?") },
            text = { Text("This deletes your authenticated Firebase account and profile document. Note: Google may require recent sign-in for sensitive account deletion.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deleteAccount(credentialManager) {}
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ext.errorSoft)
                ) { Text("Delete Account", color = Color.White) }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") } }
        )
    }
}
