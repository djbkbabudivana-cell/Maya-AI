package com.babudivana.maya.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Screenshot
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwipeVertical
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.babudivana.maya.core.MayaViewModel
import com.babudivana.maya.permissions.PermissionHelper
import com.babudivana.maya.settings.AppLanguage
import com.babudivana.maya.ui.components.BrandSignature
import com.babudivana.maya.ui.components.LiveWaveformBars
import com.babudivana.maya.ui.components.MayaAvatarGlow
import com.babudivana.maya.ui.components.MayaGlassCard
import com.babudivana.maya.ui.components.StatusPill
import com.babudivana.maya.ui.navigation.MayaRoutes
import com.babudivana.maya.ui.theme.LocalMayaColors
import java.util.Calendar

@Composable
fun HomeScreen(
    viewModel: MayaViewModel,
    onNavigate: (String) -> Unit
) {
    val context = LocalContext.current
    val ext = LocalMayaColors.current
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
    val ttsState by viewModel.ttsState.collectAsStateWithLifecycle()
    val isThinking by viewModel.isThinking.collectAsStateWithLifecycle()
    val latestTask by viewModel.latestTask.collectAsStateWithLifecycle()
    val deviceReport by viewModel.deviceReport.collectAsStateWithLifecycle()
    val a11yConnected by viewModel.accessibilityConnected.collectAsStateWithLifecycle()
    val alwaysOnState by viewModel.alwaysOnState.collectAsStateWithLifecycle()

    var commandInput by remember { mutableStateOf("") }

    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshSystemStatus()
        if (granted) viewModel.startVoiceListening()
        else viewModel.postBanner("Microphone permission is required for voice commands.")
    }

    val userName = profile?.nickname?.ifBlank { profile?.fullName }.orEmpty()
    val hour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    val greeting = remember(userName, hour) {
        val nameSuffix = if (userName.isNotBlank()) ", $userName" else ""
        when {
            hour < 12 -> "Good morning$nameSuffix! Ready to assist."
            hour < 17 -> "Good afternoon$nameSuffix! What would you like to do?"
            else -> "Good evening$nameSuffix! Maya is ready to help."
        }
    }

    val statusText = when {
        voiceState.isListening -> "Listening..."
        isThinking -> "Thinking (${prefs.brainMode.label})..."
        ttsState.isSpeaking -> "Speaking..."
        else -> "${prefs.brainMode.label} • ${if (deviceReport.isOnline) deviceReport.networkType else "Offline"}"
    }
    val statusDot = when {
        voiceState.isListening -> ext.glowSecondary
        isThinking -> ext.accentCyan
        ttsState.isSpeaking -> ext.success
        deviceReport.isOnline -> ext.success
        else -> ext.warning
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header Branding
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "MAYA AI",
                        style = MaterialTheme.typography.displayMedium.copy(
                            letterSpacing = 2.sp,
                            brush = Brush.linearGradient(listOf(ext.glowPrimary, ext.glowSecondary))
                        )
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        BrandSignature()
                        com.babudivana.maya.ui.components.MadeInIndiaBadge(compact = true)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { onNavigate(MayaRoutes.SETTINGS) },
                        modifier = Modifier.testTag("home_settings_shortcut")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Settings",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(
                        onClick = { onNavigate(MayaRoutes.PROFILE) },
                        modifier = Modifier.testTag("home_profile_shortcut")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = "Profile",
                            tint = ext.glowSecondary
                        )
                    }
                }
            }
        }

        // Hero Avatar + Status + Mic Control
        item {
            MayaGlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = ext.glowPrimary.copy(alpha = 0.42f)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    StatusPill(label = statusText, dotColor = statusDot)
                    Spacer(Modifier.height(10.dp))
                    MayaAvatarGlow(
                        size = 132.dp,
                        isActive = voiceState.isListening || isThinking || ttsState.isSpeaking
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = greeting,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    AnimatedVisibility(visible = voiceState.partialText.isNotBlank()) {
                        Text(
                            text = "\"${voiceState.partialText}\"",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ext.glowSecondary,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    LiveWaveformBars(
                        isActive = voiceState.isListening || ttsState.isSpeaking,
                        level = voiceState.rmsDb,
                        barCount = 26,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                    Spacer(Modifier.height(12.dp))

                    // Primary Mic Orb
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    if (voiceState.isListening) listOf(ext.glowSecondary, ext.errorSoft)
                                    else listOf(ext.glowPrimary, ext.glowSecondary)
                                )
                            )
                            .border(2.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                            .testTag("home_mic_button")
                            .clickable {
                                if (voiceState.isListening) {
                                    viewModel.stopVoiceListening()
                                } else if (PermissionHelper.hasMicrophonePermission(context)) {
                                    viewModel.startVoiceListening()
                                } else {
                                    micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (voiceState.isListening) Icons.Default.MicOff else Icons.Default.Mic,
                            contentDescription = if (voiceState.isListening) "Stop listening" else "Start voice command",
                            tint = Color.White,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (voiceState.isListening) "Tap to stop" else "Tap and speak your command",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Voice error notice if any
        if (!voiceState.errorMessage.isNullOrBlank()) {
            item {
                MayaGlassCard(borderColor = ext.warning.copy(alpha = 0.5f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.WarningAmber, contentDescription = null, tint = ext.warning)
                        Text(
                            text = voiceState.errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Text Command Input Entry
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = commandInput,
                    onValueChange = { commandInput = it },
                    placeholder = {
                        Text(
                            "Type a command, e.g. \"Open YouTube and scroll down\"",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ext.glowPrimary,
                        unfocusedBorderColor = ext.cardBorderSubtle,
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_command_input")
                )
                Button(
                    onClick = {
                        val cmd = commandInput.trim()
                        if (cmd.isNotBlank()) {
                            viewModel.sendCommand(cmd)
                            commandInput = ""
                            onNavigate(MayaRoutes.CHAT)
                        }
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = ext.glowPrimary),
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier
                        .size(52.dp)
                        .testTag("home_send_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send command", tint = Color.White)
                }
            }
        }

        // Quick Device Control Bar
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Quick Device Control", style = MaterialTheme.typography.titleMedium)
                    StatusPill(
                        label = if (a11yConnected) "Service On" else "Needs Access",
                        dotColor = if (a11yConnected) ext.success else ext.warning
                    )
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionChip("Premium", Icons.Default.WorkspacePremium) {
                        onNavigate(MayaRoutes.PREMIUM_HUB)
                    }
                    QuickActionChip(
                        if (alwaysOnState.status == com.babudivana.maya.voice.service.AlwaysOnStatus.ACTIVE) "Always-On: ON" else "Always-On",
                        Icons.Default.GraphicEq
                    ) {
                        onNavigate(MayaRoutes.ALWAYS_ON_VOICE)
                    }
                    QuickActionChip("Flashlight", Icons.Default.FlashlightOn) {
                        viewModel.toggleFlashlight()
                    }
                    QuickActionChip("Lock Screen", Icons.Default.Lock) {
                        viewModel.runDeviceAction("Lock Screen") { viewModel.container.deviceController.lockScreen() }
                    }
                    QuickActionChip("Home", Icons.Default.Home) {
                        viewModel.runDeviceAction("Home") { viewModel.container.deviceController.goHome() }
                    }
                    QuickActionChip("Scroll Down", Icons.Default.SwipeVertical) {
                        viewModel.runDeviceAction("Scroll Down") { viewModel.container.deviceController.scroll("down") }
                    }
                    QuickActionChip("Screenshot", Icons.Default.Screenshot) {
                        viewModel.runDeviceAction("Screenshot") { viewModel.container.deviceController.takeScreenshot() }
                    }
                    QuickActionChip("All Controls", Icons.Default.PhoneAndroid) {
                        onNavigate(MayaRoutes.DEVICE_CONTROL)
                    }
                }
            }
        }

        // Active Task Verification Status
        item {
            MayaGlassCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = { onNavigate(MayaRoutes.TASKS) },
                borderColor = when (latestTask?.status) {
                    "COMPLETED" -> ext.success.copy(alpha = 0.45f)
                    "WAITING_PERMISSION", "PARTIAL" -> ext.warning.copy(alpha = 0.45f)
                    "FAILED" -> ext.errorSoft.copy(alpha = 0.45f)
                    else -> ext.cardBorderSubtle
                }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (latestTask?.status == "COMPLETED") Icons.Default.Verified else Icons.Default.TaskAlt,
                        contentDescription = null,
                        tint = if (latestTask?.status == "COMPLETED") ext.success else ext.glowPrimary
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (latestTask != null) "Latest Task: ${latestTask!!.status}" else "Task Verification Engine Ready",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = latestTask?.summary ?: "Every action is executed, verified, and logged honestly.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Dashboard Shortcuts Grid
        item {
            Text("Quick Shortcuts", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    ShortcutTile("Chat", "AI Conversations", Icons.Default.ChatBubble, ext.glowPrimary, Modifier.weight(1f)) {
                        onNavigate(MayaRoutes.CHAT)
                    }
                    ShortcutTile("Recording", "Audio Studio", Icons.Default.GraphicEq, ext.glowSecondary, Modifier.weight(1f)) {
                        onNavigate(MayaRoutes.RECORDING)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    ShortcutTile("Memory", "Personal Vault", Icons.Default.Psychology, ext.accentCyan, Modifier.weight(1f)) {
                        onNavigate(MayaRoutes.MEMORY)
                    }
                    ShortcutTile("Voice Studio", "Indian TTS Voices", Icons.Default.RecordVoiceOver, ext.success, Modifier.weight(1f)) {
                        onNavigate(MayaRoutes.VOICE_STUDIO)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    ShortcutTile("AI Brain", "Hybrid Router", Icons.Default.AutoAwesome, ext.glowPrimary, Modifier.weight(1f)) {
                        onNavigate(MayaRoutes.AI_BRAIN)
                    }
                    ShortcutTile("Profile", "10 Smart Boards", Icons.Default.Person, ext.glowSecondary, Modifier.weight(1f)) {
                        onNavigate(MayaRoutes.PROFILE)
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    val ext = LocalMayaColors.current
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
        border = androidx.compose.foundation.BorderStroke(1.dp, ext.cardBorderSubtle)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = label, tint = ext.glowSecondary, modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun ShortcutTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    MayaGlassCard(
        modifier = modifier,
        onClick = onClick,
        borderColor = accent.copy(alpha = 0.30f)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
