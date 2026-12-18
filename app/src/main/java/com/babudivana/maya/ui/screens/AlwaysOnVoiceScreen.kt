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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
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
import com.babudivana.maya.permissions.PermissionHelper
import com.babudivana.maya.ui.components.MayaGlassCard
import com.babudivana.maya.ui.components.MayaTopBar
import com.babudivana.maya.ui.components.StatusPill
import com.babudivana.maya.ui.navigation.MayaRoutes
import com.babudivana.maya.ui.theme.LocalMayaColors
import com.babudivana.maya.voice.service.AlwaysOnStatus

@Composable
fun AlwaysOnVoiceScreen(
    viewModel: MayaViewModel,
    licenseViewModel: com.babudivana.maya.licensing.LicenseViewModel,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit
) {
    val context = LocalContext.current
    val ext = LocalMayaColors.current
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val perms by viewModel.permissions.collectAsStateWithLifecycle()
    val svcState by viewModel.alwaysOnState.collectAsStateWithLifecycle()
    val adminActive by viewModel.deviceAdminActive.collectAsStateWithLifecycle()
    val licenseState by licenseViewModel.uiState.collectAsStateWithLifecycle()
    val hasAlwaysOnEntitlement = licenseState.entitlements.canUseAlwaysOnVoice

    var wakePhraseInput by remember(prefs.wakePhrase) { mutableStateOf(prefs.wakePhrase) }

    LaunchedEffect(Unit) {
        viewModel.refreshSystemStatus()
    }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshSystemStatus()
        viewModel.startAlwaysOnService()
    }

    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshSystemStatus()
        if (granted) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !PermissionHelper.hasNotificationPermission(context)) {
                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                viewModel.startAlwaysOnService()
            }
        } else {
            viewModel.postBanner("Microphone permission is required for Always-On Voice Mode.")
        }
    }

    val requestStartService = {
        if (!hasAlwaysOnEntitlement) {
            viewModel.postBanner("MAYA AI Premium or Owner License is required for Always-On Voice Mode.")
            onNavigate(MayaRoutes.PREMIUM_HUB)
        } else if (!PermissionHelper.hasMicrophonePermission(context)) {
            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !PermissionHelper.hasNotificationPermission(context)) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.startAlwaysOnService()
        }
    }

    val statusDotColor = when (svcState.status) {
        AlwaysOnStatus.ACTIVE -> ext.success
        AlwaysOnStatus.INACTIVE -> MaterialTheme.colorScheme.onSurfaceVariant
        AlwaysOnStatus.PERMISSION_REQUIRED -> ext.warning
        AlwaysOnStatus.SERVICE_INTERRUPTED -> ext.errorSoft
        AlwaysOnStatus.MICROPHONE_UNAVAILABLE -> ext.errorSoft
    }

    Column(modifier = Modifier.fillMaxSize()) {
        MayaTopBar(
            title = "Always-On Voice Mode",
            subtitle = "Foreground Mic • \"${prefs.wakePhrase}\" • Lock Safety",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!hasAlwaysOnEntitlement) {
                item {
                    MayaGlassCard(borderColor = ext.glowSecondary.copy(alpha = 0.6f)) {
                        Text("Premium Feature Locked", style = MaterialTheme.typography.titleSmall, color = ext.glowSecondary)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Always-On \"Hey Maya\" Voice Mode requires an active Premium, Lifetime, or Owner License.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = { onNavigate(MayaRoutes.PREMIUM_HUB) },
                            colors = ButtonDefaults.buttonColors(containerColor = ext.glowSecondary),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Open MAYA AI Premium", color = Color.White)
                        }
                    }
                }
            }
            // Live Service Status & Controls
            item {
                MayaGlassCard(
                    borderColor = if (svcState.status == AlwaysOnStatus.ACTIVE) ext.success.copy(alpha = 0.55f) else ext.glowPrimary.copy(alpha = 0.35f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Assistant Status", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(6.dp))
                            StatusPill(
                                label = svcState.status.label.uppercase(),
                                dotColor = statusDotColor
                            )
                        }
                        Switch(
                            checked = svcState.status == AlwaysOnStatus.ACTIVE || prefs.alwaysOnEnabled,
                            onCheckedChange = { enable ->
                                if (enable) requestStartService() else viewModel.stopAlwaysOnService()
                            },
                            modifier = Modifier.testTag("always_on_master_switch")
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = when (svcState.status) {
                            AlwaysOnStatus.ACTIVE -> when {
                                svcState.isProcessing -> "Processing your command via Hybrid AI Brain..."
                                svcState.isListeningForCommand -> "Wake phrase detected — listening for your command..."
                                else -> "Persistent notification active. Listening locally for \"${svcState.wakePhrase}\"."
                            }
                            AlwaysOnStatus.INACTIVE -> "Enable Always-On Voice Mode to show a persistent notification with an instant Stop Listening control."
                            AlwaysOnStatus.PERMISSION_REQUIRED -> svcState.errorDetail ?: "Microphone permission is required."
                            AlwaysOnStatus.SERVICE_INTERRUPTED -> svcState.errorDetail ?: "Service was interrupted by Android."
                            AlwaysOnStatus.MICROPHONE_UNAVAILABLE -> svcState.errorDetail ?: "Speech recognizer or microphone is busy."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { requestStartService() },
                            enabled = svcState.status != AlwaysOnStatus.ACTIVE,
                            colors = ButtonDefaults.buttonColors(containerColor = ext.glowPrimary),
                            modifier = Modifier.weight(1f).testTag("always_on_start_btn")
                        ) {
                            Icon(Icons.Default.Mic, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Text("  Start", color = Color.White)
                        }
                        OutlinedButton(
                            onClick = { viewModel.stopAlwaysOnService() },
                            modifier = Modifier.weight(1f).testTag("always_on_stop_btn")
                        ) {
                            Icon(Icons.Default.StopCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text("  Stop Listening")
                        }
                    }
                }
            }

            // Live Activity Readout
            item {
                MayaGlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(
                            imageVector = if (svcState.status == AlwaysOnStatus.ACTIVE) Icons.Default.GraphicEq else Icons.Default.MicOff,
                            contentDescription = null,
                            tint = if (svcState.status == AlwaysOnStatus.ACTIVE) ext.glowSecondary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text("Live Listening Readout", style = MaterialTheme.typography.titleSmall)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Last heard: ${svcState.lastHeardText.ifBlank { "No speech detected yet." }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Last reply: ${svcState.lastResponseText.ifBlank { "No voice response sent yet." }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Wake Phrase Configuration + Test
            item {
                MayaGlassCard {
                    Text("Wake Phrase Configuration", style = MaterialTheme.typography.titleMedium, color = ext.glowSecondary)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = wakePhraseInput,
                        onValueChange = { wakePhraseInput = it },
                        label = { Text("Wake phrase (default: Hey Maya)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("wake_phrase_input")
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { viewModel.setWakePhrase(wakePhraseInput) },
                            colors = ButtonDefaults.buttonColors(containerColor = ext.glowSecondary),
                            modifier = Modifier.weight(1f).testTag("save_wake_phrase_btn")
                        ) {
                            Text("Save Phrase", color = Color.White)
                        }
                        OutlinedButton(
                            onClick = { viewModel.testWakePhrase() },
                            modifier = Modifier.weight(1f).testTag("test_wake_phrase_btn")
                        ) {
                            Icon(Icons.Default.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text("  Test Wake")
                        }
                    }
                }
            }

            // Lock Screen Assistant & Privacy Guard
            item {
                MayaGlassCard(borderColor = ext.accentCyan.copy(alpha = 0.45f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.Shield, contentDescription = null, tint = ext.accentCyan, modifier = Modifier.size(18.dp))
                                Text("Lock Screen Assistance", style = MaterialTheme.typography.titleSmall)
                            }
                            Text(
                                "When locked, allows safe commands (time, date, flashlight, alarm, timer, volume, lock). Blocks private messages, memories, passwords, OTP & account info.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = prefs.lockScreenAssistEnabled,
                            onCheckedChange = { viewModel.setLockScreenAssist(it) },
                            modifier = Modifier.testTag("lock_screen_assist_switch")
                        )
                    }
                }
            }

            // Device Admin (Screen Lock), Accessibility, Battery, Permissions
            item {
                MayaGlassCard {
                    Text("Supporting Controls", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = ext.glowPrimary, modifier = Modifier.size(18.dp))
                                Text("Screen Lock (Device Admin)", style = MaterialTheme.typography.titleSmall)
                            }
                            StatusPill(
                                label = if (adminActive) "ACTIVE" else "NOT ACTIVATED",
                                dotColor = if (adminActive) ext.success else ext.warning
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                if (adminActive) {
                                    PermissionHelper.deactivateDeviceAdmin(context)
                                    viewModel.refreshSystemStatus()
                                } else {
                                    PermissionHelper.openDeviceAdminActivation(context)
                                }
                            }
                        ) {
                            Text(if (adminActive) "Deactivate" else "Activate")
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { PermissionHelper.openBatteryOptimizationSettings(context) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.BatterySaver, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(if (perms.isIgnoringBatteryOptimizations) "  Unrestricted" else "  Battery Guide")
                        }
                        OutlinedButton(
                            onClick = { onNavigate(MayaRoutes.PERMISSION_DASHBOARD) },
                            modifier = Modifier.weight(1f).testTag("open_permission_dashboard_btn")
                        ) {
                            Icon(Icons.Default.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text("  Permissions")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { PermissionHelper.openAccessibilitySettings(context) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Accessibility")
                        }
                        OutlinedButton(
                            onClick = { onNavigate(MayaRoutes.RECORDING) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Manage Audio")
                        }
                    }
                }
            }

            // Honest Privacy & Android Limitations Notice
            item {
                MayaGlassCard(borderColor = ext.warning.copy(alpha = 0.45f)) {
                    Text("Privacy & Android Limits", style = MaterialTheme.typography.titleSmall, color = ext.warning)
                    Spacer(Modifier.height(6.dp))
                    Text("• No hidden microphone access: a persistent notification with Stop Listening stays visible whenever Always-On runs.", style = MaterialTheme.typography.bodySmall)
                    Text("• Background microphone audio is never saved to storage and is never streamed continuously to the cloud.", style = MaterialTheme.typography.bodySmall)
                    Text("• Android prevents force-stopped apps from auto-restarting, and OEM battery savers may interrupt background services.", style = MaterialTheme.typography.bodySmall)
                    Text("• Maya cannot bypass your lock screen PIN, password, biometrics, OTP, or banking protections.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
