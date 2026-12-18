package com.babudivana.maya.ui.screens

import android.util.Patterns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.babudivana.maya.core.MayaViewModel
import com.babudivana.maya.database.ProfileEntity
import com.babudivana.maya.permissions.PermissionHelper
import com.babudivana.maya.settings.AppLanguage
import com.babudivana.maya.settings.BrainMode
import com.babudivana.maya.settings.ThemeVariant
import com.babudivana.maya.ui.components.EmptyStateView
import com.babudivana.maya.ui.components.MayaGlassCard
import com.babudivana.maya.ui.components.MayaTopBar
import com.babudivana.maya.ui.components.StatusPill
import com.babudivana.maya.ui.navigation.MayaRoutes
import com.babudivana.maya.ui.theme.LocalMayaColors
import com.babudivana.maya.utils.Formatters

@Composable
fun PersonalInfoBoardScreen(viewModel: MayaViewModel, onBack: () -> Unit) {
    val ext = LocalMayaColors.current
    val existing by viewModel.profile.collectAsStateWithLifecycle()

    var fullName by remember(existing) { mutableStateOf(existing?.fullName.orEmpty()) }
    var nickname by remember(existing) { mutableStateOf(existing?.nickname.orEmpty()) }
    var email by remember(existing) { mutableStateOf(existing?.email.orEmpty()) }
    var phone by remember(existing) { mutableStateOf(existing?.phone.orEmpty()) }
    var city by remember(existing) { mutableStateOf(existing?.city.orEmpty()) }
    var occupation by remember(existing) { mutableStateOf(existing?.occupation.orEmpty()) }
    var birthday by remember(existing) { mutableStateOf(existing?.birthday.orEmpty()) }
    var bio by remember(existing) { mutableStateOf(existing?.bio.orEmpty()) }
    var greeting by remember(existing) { mutableStateOf(existing?.preferredGreeting ?: "Hello") }
    var validationError by remember { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        MayaTopBar(title = "1. Personal Information", subtitle = "Stored privately in Room database", onBack = onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                OutlinedTextField(fullName, { fullName = it }, label = { Text("Full Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
            item {
                OutlinedTextField(nickname, { nickname = it }, label = { Text("What should Maya call you?") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
            item {
                OutlinedTextField(email, { email = it }, label = { Text("Email (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
            item {
                OutlinedTextField(phone, { phone = it }, label = { Text("Phone (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
            item {
                OutlinedTextField(city, { city = it }, label = { Text("City / Location") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
            item {
                OutlinedTextField(occupation, { occupation = it }, label = { Text("Occupation") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
            item {
                OutlinedTextField(birthday, { birthday = it }, label = { Text("Birthday (DD/MM/YYYY)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
            item {
                OutlinedTextField(greeting, { greeting = it }, label = { Text("Preferred Greeting") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
            item {
                OutlinedTextField(bio, { bio = it }, label = { Text("About You") }, minLines = 3, modifier = Modifier.fillMaxWidth())
            }
            validationError?.let { err ->
                item { Text(err, color = ext.errorSoft, style = MaterialTheme.typography.bodySmall) }
            }
            item {
                Button(
                    onClick = {
                        val trimmedEmail = email.trim()
                        if (trimmedEmail.isNotBlank() && !Patterns.EMAIL_ADDRESS.matcher(trimmedEmail).matches()) {
                            validationError = "Please enter a valid email address."
                            return@Button
                        }
                        validationError = null
                        viewModel.saveProfile(
                            ProfileEntity(
                                id = 1,
                                fullName = fullName.trim(),
                                nickname = nickname.trim(),
                                email = trimmedEmail,
                                phone = phone.trim(),
                                city = city.trim(),
                                occupation = occupation.trim(),
                                birthday = birthday.trim(),
                                bio = bio.trim(),
                                preferredGreeting = greeting.trim().ifBlank { "Hello" }
                            )
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ext.glowPrimary),
                    modifier = Modifier.fillMaxWidth().testTag("profile_save_info_btn")
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, tint = Color.White)
                    Spacer(Modifier.size(8.dp))
                    Text("Save Personal Information", color = Color.White)
                }
            }
        }
    }
}

@Composable
fun PreferencesBoardScreen(viewModel: MayaViewModel, onBack: () -> Unit) {
    val ext = LocalMayaColors.current
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize()) {
        MayaTopBar(title = "2. Preferences", subtitle = "Language, Brain Mode & Interaction", onBack = onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                MayaGlassCard {
                    Text("AI Conversation Language", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "The app interface uses English only. This controls your spoken & AI chat language.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = prefs.language == lang,
                                onClick = { viewModel.setLanguage(lang) },
                                label = { Text(lang.displayName) }
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("AI Brain Mode", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BrainMode.entries.forEach { mode ->
                            FilterChip(
                                selected = prefs.brainMode == mode,
                                onClick = { viewModel.setBrainMode(mode) },
                                label = { Text(mode.label.substringBefore(" ")) }
                            )
                        }
                    }
                }
            }
            item {
                MayaGlassCard {
                    ToggleRow("Auto-Speak Maya Replies", prefs.autoSpeakReplies) { viewModel.setAutoSpeak(it) }
                    ToggleRow("Wake Greeting on Home", prefs.wakeGreetingEnabled) { viewModel.setWakeGreeting(it) }
                    ToggleRow("Confirm Device Actions First", prefs.confirmDeviceActions) { viewModel.setConfirmActions(it) }
                    ToggleRow("Haptic Feedback", prefs.hapticsEnabled) { viewModel.setHaptics(it) }
                    ToggleRow("Notifications", prefs.notificationsEnabled) { viewModel.setNotifications(it) }
                }
            }
            item {
                OutlinedButton(onClick = { viewModel.resetPreferences() }, modifier = Modifier.fillMaxWidth()) {
                    Text("Reset All Preferences", color = ext.errorSoft)
                }
            }
        }
    }
}

@Composable
fun DeviceInfoBoardScreen(viewModel: MayaViewModel, onBack: () -> Unit) {
    val ext = LocalMayaColors.current
    val report by viewModel.deviceReport.collectAsStateWithLifecycle()
    val perms by viewModel.permissions.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { viewModel.refreshSystemStatus() }

    Column(modifier = Modifier.fillMaxSize()) {
        MayaTopBar(title = "5. Device Information", subtitle = "Live Hardware & Capability Check", onBack = onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                MayaGlassCard(borderColor = ext.accentCyan.copy(alpha = 0.45f)) {
                    InfoRow("Device", "${report.manufacturer} ${report.model}")
                    InfoRow("Android Version", "${report.androidVersion} (API ${report.apiLevel})")
                    InfoRow("CPU Architecture", report.abiList)
                    InfoRow("CPU Cores", "${report.cpuCores}")
                    InfoRow("RAM", "${report.availableRamMb} MB free / ${report.totalRamMb} MB total")
                    InfoRow("Internal Storage", "${Formatters.formatStorageGb(report.freeStorageGb)} free / ${Formatters.formatStorageGb(report.totalStorageGb)} total")
                    InfoRow("Network", "${report.networkType} (${if (report.isOnline) "Connected" else "Offline"})")
                    Spacer(Modifier.height(6.dp))
                    Text("Recommended Local AI Tier", style = MaterialTheme.typography.labelLarge, color = ext.accentCyan)
                    Text(report.recommendedOfflineTier, style = MaterialTheme.typography.bodySmall)
                }
            }
            item {
                MayaGlassCard {
                    Text("Permission Capabilities", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    InfoRow("Microphone", if (perms.hasMicrophone) "Granted" else "Not Granted")
                    InfoRow("Notifications", if (perms.hasNotifications) "Granted" else "Not Granted")
                    InfoRow("Accessibility Service", if (perms.accessibilityConnected) "Connected" else "Disconnected")
                }
            }
        }
    }
}

@Composable
fun ChatHistoryBoardScreen(
    viewModel: MayaViewModel,
    onBack: () -> Unit,
    onOpenChat: () -> Unit
) {
    val ext = LocalMayaColors.current
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize()) {
        MayaTopBar(title = "6. Chat History", subtitle = "${conversations.size} saved conversations", onBack = onBack)
        if (conversations.isEmpty()) {
            EmptyStateView(
                icon = Icons.Default.History,
                title = "No Chat History Yet",
                subtitle = "Start talking to Maya to build persistent conversation history."
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(conversations, key = { it.id }) { conv ->
                    MayaGlassCard(onClick = {
                        viewModel.selectConversation(conv.id)
                        onOpenChat()
                    }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(conv.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${conv.messageCount} messages • ${Formatters.formatDateTime(conv.updatedAt)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { viewModel.deleteConversation(conv.id) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete conversation", tint = ext.errorSoft)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CustomizationBoardScreen(viewModel: MayaViewModel, onBack: () -> Unit) {
    val ext = LocalMayaColors.current
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    var note by remember(prefs.customPersonalityNote) { mutableStateOf(prefs.customPersonalityNote) }

    Column(modifier = Modifier.fillMaxSize()) {
        MayaTopBar(title = "8. Customization", subtitle = "Neon Themes & Personality Style", onBack = onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                MayaGlassCard {
                    Text("Visual Theme Palette", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeVariant.entries.forEach { variant ->
                            val selected = prefs.themeVariant == variant
                            MayaGlassCard(
                                onClick = { viewModel.setTheme(variant) },
                                borderColor = if (selected) ext.glowSecondary else ext.cardBorderSubtle
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(variant.label, style = MaterialTheme.typography.titleSmall)
                                    if (selected) StatusPill("ACTIVE", ext.success)
                                }
                            }
                        }
                    }
                }
            }
            item {
                MayaGlassCard {
                    Text("Maya Personality Note", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        placeholder = { Text("e.g. Keep replies short and friendly with light humor") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            viewModel.setPersonalityNote(note.trim())
                            viewModel.postBanner("Personality customization saved.")
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ext.glowPrimary),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Save Personality Style", color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
fun AdvancedSettingsBoardScreen(
    viewModel: MayaViewModel,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit
) {
    val context = LocalContext.current
    val ext = LocalMayaColors.current
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val cacheBytes by viewModel.cacheBytes.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize()) {
        MayaTopBar(title = "9. Advanced Settings", subtitle = "Safety, Diagnostics & Models", onBack = onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                MayaGlassCard {
                    Text("Online Model Selection", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = prefs.onlineModelName == "gemini-4-hydrogen",
                            onClick = { viewModel.setOnlineModel("gemini-4-hydrogen") },
                            label = { Text("gemini-4-hydrogen") }
                        )
                        FilterChip(
                            selected = prefs.onlineModelName == "gemini-3.5-flash-lite",
                            onClick = { viewModel.setOnlineModel("gemini-3.5-flash-lite") },
                            label = { Text("flash-lite") }
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    ToggleRow("Require Action Confirmation", prefs.confirmDeviceActions) { viewModel.setConfirmActions(it) }
                }
            }
            item {
                MayaGlassCard(onClick = { onNavigate(MayaRoutes.ALWAYS_ON_VOICE) }) {
                    Text("Always-On Voice Mode (\"Hey Maya\")", style = MaterialTheme.typography.titleSmall, color = ext.glowPrimary)
                    Text("Configure wake phrase, foreground mic service & lock-screen safety.", style = MaterialTheme.typography.bodySmall)
                }
            }
            item {
                MayaGlassCard(onClick = { onNavigate(MayaRoutes.PERMISSION_DASHBOARD) }) {
                    Text("Permission Management Dashboard", style = MaterialTheme.typography.titleSmall, color = ext.accentCyan)
                    Text("Manage Runtime, Foreground, Accessibility, Device Admin & Battery.", style = MaterialTheme.typography.bodySmall)
                }
            }
            item {
                MayaGlassCard(onClick = { PermissionHelper.openAccessibilitySettings(context) }) {
                    Text("Android Accessibility Service", style = MaterialTheme.typography.titleSmall, color = ext.glowSecondary)
                    Text("Open Android Settings to enable or disable Maya AI Control.", style = MaterialTheme.typography.bodySmall)
                }
            }
            item {
                MayaGlassCard(onClick = { PermissionHelper.openAppDetailsSettings(context) }) {
                    Text("Android App Permissions", style = MaterialTheme.typography.titleSmall, color = ext.accentCyan)
                    Text("Manage OS-level Microphone, Notification, and Battery permissions.", style = MaterialTheme.typography.bodySmall)
                }
            }
            item {
                MayaGlassCard(onClick = { onNavigate(MayaRoutes.AI_BRAIN) }) {
                    Text("Open Hybrid AI Diagnostics", style = MaterialTheme.typography.titleSmall)
                    Text("Test live Firebase AI Logic latency and router mode.", style = MaterialTheme.typography.bodySmall)
                }
            }
            item {
                OutlinedButton(onClick = { viewModel.clearCache() }, modifier = Modifier.fillMaxWidth()) {
                    Text("Clear App Cache (${Formatters.formatFileSize(cacheBytes)})")
                }
            }
        }
    }
}

@Composable
fun BackupRestoreBoardScreen(viewModel: MayaViewModel, onBack: () -> Unit) {
    val ext = LocalMayaColors.current
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) viewModel.exportBackupToUri(uri)
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.restoreBackupFromUri(uri)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        MayaTopBar(title = "10. Backup & Restore", subtitle = "Zero-Permission Storage Access Framework", onBack = onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                MayaGlassCard(borderColor = ext.glowPrimary.copy(alpha = 0.45f)) {
                    Text("Local Vault Summary", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    InfoRow("Personal Memories", "${memories.size}")
                    InfoRow("Conversations", "${conversations.size}")
                    InfoRow("Verified Task Logs", "${tasks.size}")
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Exports a portable JSON snapshot of your Profile, Memories, Chat History, and Tasks without requiring broad storage permissions.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            item {
                Button(
                    onClick = { exportLauncher.launch("maya_ai_backup.json") },
                    colors = ButtonDefaults.buttonColors(containerColor = ext.glowPrimary),
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("backup_export_btn")
                ) {
                    Icon(Icons.Default.CloudUpload, contentDescription = null, tint = Color.White)
                    Spacer(Modifier.size(8.dp))
                    Text("Export Backup JSON", color = Color.White)
                }
            }
            item {
                OutlinedButton(
                    onClick = { importLauncher.launch(arrayOf("application/json", "text/plain")) },
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("backup_import_btn")
                ) {
                    Icon(Icons.Default.CloudDownload, contentDescription = null)
                    Spacer(Modifier.size(8.dp))
                    Text("Restore from Backup JSON")
                }
            }
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
    }
    Spacer(Modifier.height(4.dp))
}
