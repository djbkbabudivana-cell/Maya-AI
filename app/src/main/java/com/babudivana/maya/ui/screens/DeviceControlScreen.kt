package com.babudivana.maya.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Screenshot
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwipeLeft
import androidx.compose.material.icons.filled.SwipeRight
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.babudivana.maya.core.MayaViewModel
import com.babudivana.maya.permissions.PermissionHelper
import com.babudivana.maya.ui.components.MayaGlassCard
import com.babudivana.maya.ui.components.MayaTopBar
import com.babudivana.maya.ui.components.StatusPill
import com.babudivana.maya.ui.theme.LocalMayaColors

@Composable
fun DeviceControlScreen(
    viewModel: MayaViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val ext = LocalMayaColors.current
    val a11yConnected by viewModel.accessibilityConnected.collectAsStateWithLifecycle()
    val adminActive by viewModel.deviceAdminActive.collectAsStateWithLifecycle()
    val foregroundPkg by viewModel.activeForegroundPackage.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()

    var appSearch by remember { mutableStateOf("") }
    var textToType by remember { mutableStateOf("") }
    var webSearchQuery by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        viewModel.refreshSystemStatus()
    }

    val filteredApps = remember(installedApps, appSearch) {
        if (appSearch.isBlank()) installedApps
        else installedApps.filter {
            it.label.contains(appSearch, true) || it.packageName.contains(appSearch, true)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        MayaTopBar(
            title = "Device Control Engine",
            subtitle = if (a11yConnected) "Accessibility Service Connected" else "Permission Required for Gestures",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Accessibility Status & Safety Banner
            item {
                MayaGlassCard(
                    borderColor = if (a11yConnected) ext.success.copy(alpha = 0.5f) else ext.warning.copy(alpha = 0.55f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            StatusPill(
                                label = if (a11yConnected) "ACTIVE • READY" else "ACCESSIBILITY OFF",
                                dotColor = if (a11yConnected) ext.success else ext.warning
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Active package: ${foregroundPkg ?: "Waiting for window event"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Safety Guard: OTP, passwords, authentication & payment screens are automatically blocked.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { PermissionHelper.openAccessibilitySettings(context) },
                        colors = ButtonDefaults.buttonColors(containerColor = if (a11yConnected) ext.glowPrimary else ext.warning),
                        modifier = Modifier.fillMaxWidth().testTag("open_accessibility_settings_btn")
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = null, tint = if (a11yConnected) Color.White else Color.Black)
                        Spacer(Modifier.size(8.dp))
                        Text(
                            if (a11yConnected) "Manage Maya AI Control" else "Enable Maya AI Control",
                            color = if (a11yConnected) Color.White else Color.Black
                        )
                    }
                }
            }

            // Device Admin (Screen Lock) Card
            item {
                MayaGlassCard(
                    borderColor = if (adminActive) ext.success.copy(alpha = 0.5f) else ext.glowPrimary.copy(alpha = 0.45f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Screen Lock (Device Admin)", style = MaterialTheme.typography.titleSmall)
                            Spacer(Modifier.height(4.dp))
                            StatusPill(
                                label = if (adminActive) "ADMIN ACTIVE" else "NEEDS ACTIVATION",
                                dotColor = if (adminActive) ext.success else ext.warning
                            )
                            Text(
                                text = "Least-privilege <force-lock /> policy for voice screen locking.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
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
                            },
                            modifier = Modifier.testTag("device_admin_toggle_btn")
                        ) {
                            Text(if (adminActive) "Disable" else "Activate")
                        }
                    }
                }
            }

            // Native Device Utility Actions (No Accessibility Needed)
            item {
                Text("Device Utilities", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        ControlButton("Lock Screen", Icons.Default.Lock, Modifier.weight(1f)) {
                            viewModel.runDeviceAction("Lock Screen") { viewModel.container.deviceController.lockScreen() }
                        }
                        ControlButton("Torch ON", Icons.Default.FlashlightOn, Modifier.weight(1f)) {
                            viewModel.runDeviceAction("Flashlight ON") { viewModel.container.deviceController.setFlashlight(true) }
                        }
                        ControlButton("Torch OFF", Icons.Default.FlashlightOff, Modifier.weight(1f)) {
                            viewModel.runDeviceAction("Flashlight OFF") { viewModel.container.deviceController.setFlashlight(false) }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        ControlButton("Alarm 7:00", Icons.Default.Alarm, Modifier.weight(1f)) {
                            viewModel.runDeviceAction("Alarm 7:00") { viewModel.container.deviceController.setAlarm(7, 0) }
                        }
                        ControlButton("Timer 60s", Icons.Default.Timer, Modifier.weight(1f)) {
                            viewModel.runDeviceAction("Timer 60s") { viewModel.container.deviceController.setTimer(60) }
                        }
                        ControlButton("Display", Icons.Default.BrightnessHigh, Modifier.weight(1f)) {
                            viewModel.runDeviceAction("Display Settings") { viewModel.container.deviceController.openDisplaySettings() }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        ControlButton("Vol +", Icons.AutoMirrored.Filled.VolumeUp, Modifier.weight(1f)) {
                            viewModel.runDeviceAction("Volume Up") { viewModel.container.deviceController.adjustVolume("up") }
                        }
                        ControlButton("Vol -", Icons.AutoMirrored.Filled.VolumeDown, Modifier.weight(1f)) {
                            viewModel.runDeviceAction("Volume Down") { viewModel.container.deviceController.adjustVolume("down") }
                        }
                        ControlButton("Mute", Icons.AutoMirrored.Filled.VolumeOff, Modifier.weight(1f)) {
                            viewModel.runDeviceAction("Volume Mute") { viewModel.container.deviceController.adjustVolume("mute") }
                        }
                    }
                }
            }

            // Chrome Web Search
            item {
                MayaGlassCard {
                    Text("Chrome Google Search", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = webSearchQuery,
                            onValueChange = { webSearchQuery = it },
                            placeholder = { Text("Search Google in Chrome...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                if (webSearchQuery.isNotBlank()) {
                                    val q = webSearchQuery.trim()
                                    viewModel.runDeviceAction("Chrome Search: $q") {
                                        viewModel.container.deviceController.searchWebInChrome(q)
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ext.glowSecondary)
                        ) {
                            Text("Search", color = Color.White)
                        }
                    }
                }
            }

            // Global Navigation & System Actions
            item {
                Text("Global Actions", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        ControlButton("Home", Icons.Default.Home, Modifier.weight(1f)) {
                            viewModel.runDeviceAction("Home") { viewModel.container.deviceController.goHome() }
                        }
                        ControlButton("Back", Icons.AutoMirrored.Filled.ArrowBack, Modifier.weight(1f)) {
                            viewModel.runDeviceAction("Back") { viewModel.container.deviceController.goBack() }
                        }
                        ControlButton("Recents", Icons.Default.ViewCarousel, Modifier.weight(1f)) {
                            viewModel.runDeviceAction("Recents") { viewModel.container.deviceController.openRecents() }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        ControlButton("Notify", Icons.Default.Notifications, Modifier.weight(1f)) {
                            viewModel.runDeviceAction("Notifications") { viewModel.container.deviceController.openNotifications() }
                        }
                        ControlButton("Screenshot", Icons.Default.Screenshot, Modifier.weight(1f)) {
                            viewModel.runDeviceAction("Screenshot") { viewModel.container.deviceController.takeScreenshot() }
                        }
                        ControlButton("Tap Center", Icons.Default.TouchApp, Modifier.weight(1f)) {
                            viewModel.runDeviceAction("Tap Center") { viewModel.container.deviceController.tapAt(0.5f, 0.5f) }
                        }
                    }
                }
            }

            // Gestures
            item {
                Text("Scroll & Swipe Gestures", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ControlButton("Scroll Up", Icons.Default.ArrowUpward, Modifier.weight(1f)) {
                        viewModel.runDeviceAction("Scroll Up") { viewModel.container.deviceController.scroll("up") }
                    }
                    ControlButton("Scroll Down", Icons.Default.ArrowDownward, Modifier.weight(1f)) {
                        viewModel.runDeviceAction("Scroll Down") { viewModel.container.deviceController.scroll("down") }
                    }
                    ControlButton("Left", Icons.Default.SwipeLeft, Modifier.weight(1f)) {
                        viewModel.runDeviceAction("Swipe Left") { viewModel.container.deviceController.swipe("left") }
                    }
                    ControlButton("Right", Icons.Default.SwipeRight, Modifier.weight(1f)) {
                        viewModel.runDeviceAction("Swipe Right") { viewModel.container.deviceController.swipe("right") }
                    }
                }
            }

            // Enter Text into Permitted Focused Field
            item {
                MayaGlassCard {
                    Text("Enter Text (Permitted Fields Only)", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = textToType,
                            onValueChange = { textToType = it },
                            placeholder = { Text("Text for focused non-password field") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                if (textToType.isNotBlank()) {
                                    viewModel.runDeviceAction("Type Text") {
                                        viewModel.container.deviceController.typeText(textToType)
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ext.glowPrimary)
                        ) {
                            Text("Type")
                        }
                    }
                }
            }

            // Installed Applications Launcher
            item {
                Text("Installed Apps (${installedApps.size})", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = appSearch,
                    onValueChange = { appSearch = it },
                    placeholder = { Text("Search installed apps to open & verify...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            items(filteredApps.take(40), key = { it.packageName }) { app ->
                MayaGlassCard(onClick = { viewModel.launchApp(app) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(app.label, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(app.packageName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Icon(Icons.Default.OpenInNew, contentDescription = "Open ${app.label}", tint = ext.glowSecondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun ControlButton(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 12.dp),
        modifier = modifier
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(20.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
