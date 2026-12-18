package com.babudivana.maya.ui.screens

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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.babudivana.maya.ui.components.BrandSignature
import com.babudivana.maya.ui.components.MayaAvatarGlow
import com.babudivana.maya.ui.components.MayaGlassCard
import com.babudivana.maya.ui.components.MayaTopBar
import com.babudivana.maya.ui.navigation.MayaRoutes
import com.babudivana.maya.ui.theme.LocalMayaColors

private data class MoreMenuItem(
    val title: String,
    val subtitle: String,
    val route: String,
    val icon: ImageVector
)

@Composable
fun MoreScreen(onNavigate: (String) -> Unit) {
    val ext = LocalMayaColors.current
    val items = listOf(
        MoreMenuItem("MAYA AI Premium", "License status, Owner dashboard, plans & activation", MayaRoutes.PREMIUM_HUB, Icons.Default.WorkspacePremium),
        MoreMenuItem("Always-On Voice Mode", "\"Hey Maya\" foreground mic service & lock safety", MayaRoutes.ALWAYS_ON_VOICE, Icons.Default.Mic),
        MoreMenuItem("Permission Dashboard", "Runtime, Foreground, Accessibility & Device Admin", MayaRoutes.PERMISSION_DASHBOARD, Icons.Default.Security),
        MoreMenuItem("Device Control", "Lock, torch, alarms, gestures & app launcher", MayaRoutes.DEVICE_CONTROL, Icons.Default.PhoneAndroid),
        MoreMenuItem("Audio Recording Studio", "User-initiated voice notes with waveform & playback", MayaRoutes.RECORDING, Icons.Default.GraphicEq),
        MoreMenuItem("Voice Studio", "Indian TTS voice selection, speed, pitch & preview", MayaRoutes.VOICE_STUDIO, Icons.Default.RecordVoiceOver),
        MoreMenuItem("Hybrid AI Brain", "Offline tier, Firebase AI Logic & live ping test", MayaRoutes.AI_BRAIN, Icons.Default.AutoAwesome),
        MoreMenuItem("Task Verification Log", "Inspect every executed action & real verification status", MayaRoutes.TASKS, Icons.Default.TaskAlt),
        MoreMenuItem("Settings Dashboard", "Language, themes, permissions, cache & privacy", MayaRoutes.SETTINGS, Icons.Default.Settings),
        MoreMenuItem("Help & Support", "Verified WhatsApp license support (+91 9875128744)", MayaRoutes.LICENSE_SUPPORT, Icons.Default.SupportAgent),
        MoreMenuItem("About Maya AI", "Brand identity, capabilities & Android limits", MayaRoutes.ABOUT, Icons.Default.Info)
    )

    Column(modifier = Modifier.fillMaxSize()) {
        MayaTopBar(title = "More Tools", subtitle = "Control engines, studios & diagnostics")

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(items, key = { it.route }) { item ->
                MayaGlassCard(onClick = { onNavigate(item.route) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(item.icon, contentDescription = item.title, tint = ext.glowSecondary, modifier = Modifier.size(26.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, style = MaterialTheme.typography.titleMedium)
                            Text(item.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                    }
                }
            }
            item {
                Spacer(Modifier.height(6.dp))
                Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    BrandSignature()
                }
            }
        }
    }
}

@Composable
fun AboutMayaScreen(onBack: () -> Unit) {
    val ext = LocalMayaColors.current
    Column(modifier = Modifier.fillMaxSize()) {
        MayaTopBar(title = "About Maya AI", subtitle = "MAYA AI – MADE IN INDIA", onBack = onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    MayaAvatarGlow(size = 148.dp, isActive = false)
                    Text(
                        "MAYA AI",
                        style = MaterialTheme.typography.displayMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 3.sp,
                            brush = Brush.linearGradient(listOf(ext.glowPrimary, ext.glowSecondary))
                        )
                    )
                    com.babudivana.maya.ui.components.PermanentDeveloperIdentityBlock(showPrefix = true)
                    Text(
                        "Version 1.0 • Package com.babudivana.maya",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "Independent private creation — not affiliated with, endorsed by, or owned by any government agency.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                MayaGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Implemented Capabilities", style = MaterialTheme.typography.titleMedium, color = ext.success)
                    Spacer(Modifier.height(6.dp))
                    Text("• Hybrid AI Brain (Offline intent engine + Firebase AI Logic Gemini online)", style = MaterialTheme.typography.bodySmall)
                    Text("• Optional Always-On \"Hey Maya\" foreground mic service with Stop Listening indicator", style = MaterialTheme.typography.bodySmall)
                    Text("• Flashlight (torch API), Alarm/Timer intents, Volume, Chrome Search & Device Admin Screen Lock", style = MaterialTheme.typography.bodySmall)
                    Text("• Persistent Room database for Chats, Memories, Tasks, Recordings & Profile", style = MaterialTheme.typography.bodySmall)
                    Text("• Real Android SpeechRecognizer & installed TextToSpeech voice studio", style = MaterialTheme.typography.bodySmall)
                    Text("• Real AccessibilityService global actions, gestures & foreground verification", style = MaterialTheme.typography.bodySmall)
                    Text("• User-initiated MediaRecorder studio with waveform & playback", style = MaterialTheme.typography.bodySmall)
                    Text("• Storage Access Framework JSON Backup & Restore", style = MaterialTheme.typography.bodySmall)
                }
            }

            item {
                MayaGlassCard(modifier = Modifier.fillMaxWidth(), borderColor = ext.warning.copy(alpha = 0.45f)) {
                    Text("Android Platform Restrictions & Safety", style = MaterialTheme.typography.titleMedium, color = ext.warning)
                    Spacer(Modifier.height(6.dp))
                    Text("• No hidden microphone access; background audio is never saved or continuously streamed to the cloud.", style = MaterialTheme.typography.bodySmall)
                    Text("• Lock-screen voice mode blocks private messages, memories, passwords, OTP & protected apps.", style = MaterialTheme.typography.bodySmall)
                    Text("• Force-stopped apps cannot auto-restart on Android; OEM battery savers may interrupt background services.", style = MaterialTheme.typography.bodySmall)
                    Text("• AccessibilityService and Device Admin (force-lock only) must be enabled manually by the user.", style = MaterialTheme.typography.bodySmall)
                    Text("• Maya never bypasses lock screen security, PIN, biometrics, OTP, or payment protections.", style = MaterialTheme.typography.bodySmall)
                    Text("• Online Gemini replies require an active internet connection.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
