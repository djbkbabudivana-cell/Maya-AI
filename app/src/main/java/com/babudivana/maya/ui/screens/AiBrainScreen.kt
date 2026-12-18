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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.babudivana.maya.core.MayaViewModel
import com.babudivana.maya.settings.BrainMode
import com.babudivana.maya.ui.components.MayaGlassCard
import com.babudivana.maya.ui.components.MayaTopBar
import com.babudivana.maya.ui.components.StatusPill
import com.babudivana.maya.ui.theme.LocalMayaColors
import com.babudivana.maya.utils.Formatters

@Composable
fun AiBrainScreen(
    viewModel: MayaViewModel,
    onBack: () -> Unit
) {
    val ext = LocalMayaColors.current
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val deviceReport by viewModel.deviceReport.collectAsStateWithLifecycle()
    val testResult by viewModel.aiTestResult.collectAsStateWithLifecycle()

    var testPrompt by remember { mutableStateOf("Say hello in one short, friendly sentence.") }

    Column(modifier = Modifier.fillMaxSize()) {
        MayaTopBar(
            title = "Hybrid AI Brain",
            subtitle = "Offline Local + Firebase AI Logic (Gemini)",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Live Status
            item {
                MayaGlassCard(borderColor = ext.glowPrimary.copy(alpha = 0.4f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(
                            label = if (deviceReport.isOnline) "ONLINE • ${deviceReport.networkType}" else "OFFLINE",
                            dotColor = if (deviceReport.isOnline) ext.success else ext.warning
                        )
                        Button(
                            onClick = { viewModel.refreshSystemStatus() },
                            colors = ButtonDefaults.buttonColors(containerColor = ext.glowPrimary.copy(alpha = 0.25f))
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = ext.glowPrimary, modifier = Modifier.size(18.dp))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Intelligent Brain Router Mode", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        BrainMode.entries.forEach { mode ->
                            val selected = prefs.brainMode == mode
                            MayaGlassCard(
                                onClick = { viewModel.setBrainMode(mode) },
                                borderColor = if (selected) ext.glowSecondary else ext.cardBorderSubtle
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(mode.label, style = MaterialTheme.typography.titleSmall)
                                        Text(mode.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (selected) Icon(Icons.Default.CheckCircle, contentDescription = "Selected", tint = ext.glowSecondary)
                                }
                            }
                        }
                    }
                }
            }

            // Online Provider Config
            item {
                MayaGlassCard {
                    Text("Online Provider • Firebase AI Logic", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Authenticated via Firebase App Check (no client API key bundled in APK). Automatic failover is active.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("Preferred Gemini Model", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = prefs.onlineModelName == "gemini-4-hydrogen",
                            onClick = { viewModel.setOnlineModel("gemini-4-hydrogen") },
                            label = { Text("gemini-4-hydrogen") }
                        )
                        FilterChip(
                            selected = prefs.onlineModelName == "gemini-3.5-flash-lite",
                            onClick = { viewModel.setOnlineModel("gemini-3.5-flash-lite") },
                            label = { Text("gemini-3.5-flash-lite") }
                        )
                    }
                }
            }

            // Hardware Readiness for Offline Brain
            item {
                MayaGlassCard(borderColor = ext.accentCyan.copy(alpha = 0.4f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Memory, contentDescription = null, tint = ext.accentCyan)
                        Text("Device Hardware Inspection", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("Device: ${deviceReport.manufacturer} ${deviceReport.model}", style = MaterialTheme.typography.bodySmall)
                    Text("OS: Android ${deviceReport.androidVersion} (API ${deviceReport.apiLevel})", style = MaterialTheme.typography.bodySmall)
                    Text("CPU: ${deviceReport.cpuCores} cores • ABI: ${deviceReport.abiList}", style = MaterialTheme.typography.bodySmall)
                    Text("RAM: ${deviceReport.availableRamMb} MB free / ${deviceReport.totalRamMb} MB total", style = MaterialTheme.typography.bodySmall)
                    Text("Storage: ${Formatters.formatStorageGb(deviceReport.freeStorageGb)} free / ${Formatters.formatStorageGb(deviceReport.totalStorageGb)} total", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Recommended Offline Tier: ${deviceReport.recommendedOfflineTier}",
                        style = MaterialTheme.typography.labelMedium,
                        color = ext.accentCyan
                    )
                }
            }

            // Live Online AI Diagnostic Test
            item {
                MayaGlassCard {
                    Text("Test Online AI Connection", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = testPrompt,
                        onValueChange = { testPrompt = it },
                        label = { Text("Test Prompt") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { viewModel.testOnlineBrain(testPrompt) },
                        enabled = !testResult.isTesting,
                        colors = ButtonDefaults.buttonColors(containerColor = ext.glowPrimary),
                        modifier = Modifier.fillMaxWidth().testTag("ai_brain_test_button")
                    ) {
                        if (testResult.isTesting) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color.White)
                            Spacer(Modifier.size(8.dp))
                            Text("Run Live Ping", color = Color.White)
                        }
                    }
                    testResult.reply?.let { reply ->
                        Spacer(Modifier.height(8.dp))
                        StatusPill(label = "SUCCESS • ${testResult.latencyMs} ms", dotColor = ext.success)
                        Spacer(Modifier.height(4.dp))
                        Text(reply, style = MaterialTheme.typography.bodyMedium)
                    }
                    testResult.error?.let { err ->
                        Spacer(Modifier.height(8.dp))
                        StatusPill(label = "ERROR", dotColor = ext.errorSoft)
                        Spacer(Modifier.height(4.dp))
                        Text(err, style = MaterialTheme.typography.bodySmall, color = ext.errorSoft)
                    }
                }
            }
        }
    }
}
