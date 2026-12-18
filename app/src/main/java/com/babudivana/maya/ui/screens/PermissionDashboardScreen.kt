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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.babudivana.maya.ui.theme.LocalMayaColors

@Composable
fun PermissionDashboardScreen(
    viewModel: MayaViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val ext = LocalMayaColors.current
    val perms by viewModel.permissions.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.refreshSystemStatus()
    }

    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { viewModel.refreshSystemStatus() }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { viewModel.refreshSystemStatus() }

    Column(modifier = Modifier.fillMaxSize()) {
        MayaTopBar(
            title = "Permission Dashboard",
            subtitle = "Runtime • Foreground • Special Access",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Runtime Permissions
            item {
                MayaGlassCard(borderColor = ext.glowPrimary.copy(alpha = 0.4f)) {
                    Text("Runtime Permissions", style = MaterialTheme.typography.titleMedium, color = ext.glowPrimary)
                    Spacer(Modifier.height(10.dp))
                    DashboardPermissionItem(
                        title = "Microphone (RECORD_AUDIO)",
                        reason = "Needed for voice commands, audio studio recording, and optional Always-On wake phrase detection.",
                        granted = perms.hasMicrophone,
                        actionLabel = if (perms.hasMicrophone) "Manage" else "Allow",
                        testTag = "perm_mic_btn"
                    ) {
                        if (perms.hasMicrophone) PermissionHelper.openAppDetailsSettings(context)
                        else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                    Spacer(Modifier.height(10.dp))
                    DashboardPermissionItem(
                        title = "Notifications (POST_NOTIFICATIONS)",
                        reason = "Shows the persistent Always-On microphone indicator with an immediate Stop Listening button.",
                        granted = perms.hasNotifications,
                        actionLabel = if (perms.hasNotifications) "Manage" else "Allow",
                        testTag = "perm_notif_btn"
                    ) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !perms.hasNotifications) {
                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            PermissionHelper.openAppDetailsSettings(context)
                        }
                    }
                }
            }

            // Foreground Service Permissions
            item {
                MayaGlassCard {
                    Text("Foreground Service Access", style = MaterialTheme.typography.titleMedium, color = ext.glowSecondary)
                    Spacer(Modifier.height(8.dp))
                    StatusPill(
                        label = "ANDROID API ${Build.VERSION.SDK_INT} • DECLARED",
                        dotColor = ext.success
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "• FOREGROUND_SERVICE & FOREGROUND_SERVICE_MICROPHONE are declared for MayaAlwaysOnVoiceService.\n• Android requires explicit user start from inside Maya and may restrict background restarts on newer APIs.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Special Access Permissions
            item {
                MayaGlassCard(borderColor = ext.accentCyan.copy(alpha = 0.45f)) {
                    Text("Special Android Access", style = MaterialTheme.typography.titleMedium, color = ext.accentCyan)
                    Spacer(Modifier.height(10.dp))

                    DashboardPermissionItem(
                        title = "Accessibility Service (Maya AI Control)",
                        reason = "Enables permitted global navigation, scrolling, tapping, and foreground app verification. Blocks OTP, password & payment screens.",
                        granted = perms.accessibilityConnected,
                        statusOverride = when {
                            perms.accessibilityConnected -> "CONNECTED"
                            perms.hasAccessibility -> "ENABLED (RECONNECT)"
                            else -> "NOT ENABLED"
                        },
                        actionLabel = "Open Settings",
                        testTag = "perm_a11y_btn"
                    ) {
                        PermissionHelper.openAccessibilitySettings(context)
                    }

                    Spacer(Modifier.height(12.dp))

                    DashboardPermissionItem(
                        title = "Device Administrator (Screen Lock Only)",
                        reason = "Least-privilege <force-lock /> policy used strictly when you ask Maya to lock your phone.",
                        granted = perms.isDeviceAdminActive,
                        statusOverride = if (perms.isDeviceAdminActive) "ACTIVE" else "INACTIVE",
                        actionLabel = if (perms.isDeviceAdminActive) "Deactivate" else "Activate",
                        testTag = "perm_admin_btn"
                    ) {
                        if (perms.isDeviceAdminActive) {
                            PermissionHelper.deactivateDeviceAdmin(context)
                            viewModel.refreshSystemStatus()
                        } else {
                            PermissionHelper.openDeviceAdminActivation(context)
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    DashboardPermissionItem(
                        title = "Battery Optimization Exemption",
                        reason = "Optional setting to reduce Android Doze interruptions while Always-On Voice Mode is active. OEM policies may still kill services.",
                        granted = perms.isIgnoringBatteryOptimizations,
                        statusOverride = if (perms.isIgnoringBatteryOptimizations) "UNRESTRICTED" else "OPTIMIZED",
                        actionLabel = "Battery Guide",
                        testTag = "perm_battery_btn"
                    ) {
                        PermissionHelper.openBatteryOptimizationSettings(context)
                    }
                }
            }

            // Refresh & App Info Button
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { viewModel.refreshSystemStatus() },
                        colors = ButtonDefaults.buttonColors(containerColor = ext.glowPrimary),
                        modifier = Modifier.weight(1f).testTag("perm_refresh_btn")
                    ) {
                        Text("Refresh Status", color = Color.White)
                    }
                    OutlinedButton(
                        onClick = { PermissionHelper.openAppDetailsSettings(context) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("App Info")
                    }
                }
            }

            // No unnecessary permissions disclosure
            item {
                MayaGlassCard(borderColor = ext.warning.copy(alpha = 0.4f)) {
                    Text("Least-Privilege Design", style = MaterialTheme.typography.titleSmall, color = ext.warning)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Maya uses Android's torch API for Flashlight (no CAMERA permission), AlarmClock intents for alarms/timers, and AudioManager for volume. Overlay, Notification Listener, and Usage Stats permissions are intentionally omitted.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun DashboardPermissionItem(
    title: String,
    reason: String,
    granted: Boolean,
    statusOverride: String? = null,
    actionLabel: String,
    testTag: String,
    onClick: () -> Unit
) {
    val ext = LocalMayaColors.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(4.dp))
                StatusPill(
                    label = statusOverride ?: if (granted) "GRANTED" else "REQUIRED",
                    dotColor = if (granted) ext.success else ext.warning
                )
            }
            OutlinedButton(
                onClick = onClick,
                modifier = Modifier.testTag(testTag)
            ) {
                Text(actionLabel)
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = reason,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
