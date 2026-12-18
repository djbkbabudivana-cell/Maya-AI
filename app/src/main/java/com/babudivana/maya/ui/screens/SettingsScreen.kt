package com.babudivana.maya.ui.screens

import android.Manifest
import android.os.Build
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.babudivana.maya.core.MayaViewModel
import com.babudivana.maya.permissions.PermissionHelper
import com.babudivana.maya.settings.AppLanguage
import com.babudivana.maya.settings.BrainMode
import com.babudivana.maya.settings.ThemeVariant
import com.babudivana.maya.ui.components.MayaGlassCard
import com.babudivana.maya.ui.components.MayaTopBar
import com.babudivana.maya.ui.components.StatusPill
import com.babudivana.maya.ui.navigation.MayaRoutes
import com.babudivana.maya.ui.theme.LocalMayaColors
import com.babudivana.maya.utils.Formatters

@Composable
fun SettingsScreen(
    viewModel: MayaViewModel,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit
) {
    val context = LocalContext.current
    val ext = LocalMayaColors.current
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val perms by viewModel.permissions.collectAsStateWithLifecycle()
    val cacheBytes by viewModel.cacheBytes.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { viewModel.refreshSystemStatus() }

    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        viewModel.refreshSystemStatus()
    }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        viewModel.refreshSystemStatus()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        MayaTopBar(
            title = "Settings Dashboard",
            subtitle = "General • Voice • AI Brain • Permissions • Privacy",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // General
            item {
                MayaGlassCard {
                    Text("General Settings", style = MaterialTheme.typography.titleMedium, color = ext.glowSecondary)
                    Spacer(Modifier.height(8.dp))
                    Text("AI Conversation Language", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "App interface stays English-only. Choose the language for voice and AI conversations.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AppLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = prefs.language == lang,
                                onClick = { viewModel.setLanguage(lang) },
                                label = { Text(lang.displayName) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Theme Palette", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ThemeVariant.entries.take(2).forEach { variant ->
                            FilterChip(
                                selected = prefs.themeVariant == variant,
                                onClick = { viewModel.setTheme(variant) },
                                label = { Text(variant.label) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ThemeVariant.entries.drop(2).forEach { variant ->
                            FilterChip(
                                selected = prefs.themeVariant == variant,
                                onClick = { viewModel.setTheme(variant) },
                                label = { Text(variant.label) }
                            )
                        }
                    }
                    SettingToggle("Notifications", prefs.notificationsEnabled) { viewModel.setNotifications(it) }
                    SettingToggle("Haptic Feedback", prefs.hapticsEnabled) { viewModel.setHaptics(it) }
                    SettingToggle("Confirm Before Device Actions", prefs.confirmDeviceActions) { viewModel.setConfirmActions(it) }
                }
            }

            // License, Voice & AI shortcuts
            item {
                MayaGlassCard(onClick = { onNavigate(MayaRoutes.PREMIUM_HUB) }, borderColor = ext.glowSecondary.copy(alpha = 0.45f)) {
                    SettingsNavRow("MAYA AI Premium & License", "My License, Activation, Plans, Owner Dashboard & Support")
                }
            }
            item {
                MayaGlassCard(onClick = { onNavigate(MayaRoutes.ALWAYS_ON_VOICE) }) {
                    SettingsNavRow("Always-On Voice Mode", "Wake phrase \"${prefs.wakePhrase}\", foreground mic & lock safety")
                }
            }
            item {
                MayaGlassCard(onClick = { onNavigate(MayaRoutes.VOICE_STUDIO) }) {
                    SettingsNavRow("Voice Settings", "Indian voices, speed ${prefs.voiceSpeed}x, pitch ${prefs.voicePitch}x")
                }
            }
            item {
                MayaGlassCard {
                    Text("AI Brain Mode", style = MaterialTheme.typography.titleMedium, color = ext.glowPrimary)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        BrainMode.entries.forEach { mode ->
                            FilterChip(
                                selected = prefs.brainMode == mode,
                                onClick = { viewModel.setBrainMode(mode) },
                                label = { Text(mode.label.substringBefore(" ")) }
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    OutlinedButton(onClick = { onNavigate(MayaRoutes.AI_BRAIN) }, modifier = Modifier.fillMaxWidth()) {
                        Text("Open AI Brain Console")
                    }
                }
            }

            // Device Permissions
            item {
                MayaGlassCard(borderColor = ext.accentCyan.copy(alpha = 0.4f)) {
                    Text("Device Permissions", style = MaterialTheme.typography.titleMedium, color = ext.accentCyan)
                    Spacer(Modifier.height(8.dp))
                    PermissionRow("Microphone", perms.hasMicrophone) {
                        micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                    PermissionRow("Notifications", perms.hasNotifications) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                    PermissionRow("Accessibility (Device Control)", perms.accessibilityConnected) {
                        PermissionHelper.openAccessibilitySettings(context)
                    }
                    OutlinedButton(
                        onClick = { onNavigate(MayaRoutes.PERMISSION_DASHBOARD) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Open Full Permission Dashboard")
                    }
                }
            }

            // Memory, Privacy, Storage
            item {
                MayaGlassCard(onClick = { onNavigate(MayaRoutes.BOARD_BACKUP) }) {
                    SettingsNavRow("Memory Backup & Restore", "Export or import Room vault JSON safely via SAF")
                }
            }
            item {
                MayaGlassCard {
                    Text("Privacy & Storage", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Conversations, memories, tasks, and audio recordings stay local on your device. Online Gemini requests use Firebase App Check without hardcoded API keys.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("App Cache: ${Formatters.formatFileSize(cacheBytes)}", style = MaterialTheme.typography.bodySmall)
                        OutlinedButton(onClick = { viewModel.clearCache() }, modifier = Modifier.testTag("settings_clear_cache_btn")) {
                            Icon(Icons.Default.CleaningServices, contentDescription = null)
                            Text("Clear Cache")
                        }
                    }
                }
            }

            item {
                MayaGlassCard(onClick = { onNavigate(MayaRoutes.ABOUT) }) {
                    SettingsNavRow("About Maya AI", "v1.0 • Developer: Babu Divana rtx")
                }
            }

            item {
                Button(
                    onClick = { viewModel.resetPreferences() },
                    colors = ButtonDefaults.buttonColors(containerColor = ext.errorSoft.copy(alpha = 0.2f)),
                    modifier = Modifier.fillMaxWidth().testTag("settings_reset_prefs_btn")
                ) {
                    Icon(Icons.Default.Restore, contentDescription = null, tint = ext.errorSoft)
                    Text("  Reset Preferences", color = ext.errorSoft)
                }
            }
        }
    }
}

@Composable
private fun SettingToggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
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
private fun PermissionRow(label: String, granted: Boolean, onAction: () -> Unit) {
    val ext = LocalMayaColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            StatusPill(
                label = if (granted) "GRANTED" else "TAP TO ENABLE",
                dotColor = if (granted) ext.success else ext.warning
            )
        }
        OutlinedButton(onClick = onAction) {
            Text(if (granted) "Manage" else "Allow")
        }
    }
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun SettingsNavRow(title: String, subtitle: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
    }
}
