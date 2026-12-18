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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import com.babudivana.maya.settings.AppLanguage
import com.babudivana.maya.ui.components.MayaGlassCard
import com.babudivana.maya.ui.components.MayaTopBar
import com.babudivana.maya.ui.components.StatusPill
import com.babudivana.maya.ui.theme.LocalMayaColors
import java.util.Locale

@Composable
fun VoiceStudioScreen(
    viewModel: MayaViewModel,
    onBack: () -> Unit
) {
    val ext = LocalMayaColors.current
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val ttsState by viewModel.ttsState.collectAsStateWithLifecycle()

    var selectedVoiceName by remember(prefs.voiceName) { mutableStateOf(prefs.voiceName) }
    var selectedLocale by remember(prefs.voiceLocale) { mutableStateOf(prefs.voiceLocale) }
    var selectedEngine by remember(prefs.ttsEnginePackage) {
        mutableStateOf(prefs.ttsEnginePackage.ifBlank { ttsState.activeEnginePackage })
    }
    var speed by remember(prefs.voiceSpeed) { mutableFloatStateOf(prefs.voiceSpeed) }
    var pitch by remember(prefs.voicePitch) { mutableFloatStateOf(prefs.voicePitch) }
    var onlyIndian by remember { mutableStateOf(true) }

    val displayedVoices = remember(ttsState.availableVoices, onlyIndian) {
        if (onlyIndian) {
            ttsState.availableVoices.filter { it.isIndian }.ifEmpty { ttsState.availableVoices }
        } else ttsState.availableVoices
    }

    Column(modifier = Modifier.fillMaxSize()) {
        MayaTopBar(
            title = "Voice Studio",
            subtitle = ttsState.statusMessage,
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Controls Card
            item {
                MayaGlassCard(borderColor = ext.glowPrimary.copy(alpha = 0.4f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(
                            label = if (ttsState.isSpeaking) "SPEAKING PREVIEW" else if (ttsState.isReady) "TTS READY" else "LOADING",
                            dotColor = if (ttsState.isReady) ext.success else ext.warning
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Auto-Speak", style = MaterialTheme.typography.bodySmall)
                            Switch(
                                checked = prefs.autoSpeakReplies,
                                onCheckedChange = { viewModel.setAutoSpeak(it) }
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Text("Preferred Language", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = selectedLocale == lang.ttsLocale && prefs.language == lang,
                                onClick = {
                                    selectedLocale = lang.ttsLocale
                                    viewModel.setLanguage(lang)
                                },
                                label = { Text(lang.name.lowercase().replaceFirstChar { it.uppercase() }) }
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Voice Speed: ${String.format(Locale.US, "%.2fx", speed)}",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Slider(
                        value = speed,
                        onValueChange = { speed = it },
                        valueRange = 0.6f..1.8f,
                        colors = SliderDefaults.colors(thumbColor = ext.glowPrimary, activeTrackColor = ext.glowPrimary)
                    )

                    Text(
                        "Voice Pitch: ${String.format(Locale.US, "%.2fx", pitch)}",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Slider(
                        value = pitch,
                        onValueChange = { pitch = it },
                        valueRange = 0.6f..1.7f,
                        colors = SliderDefaults.colors(thumbColor = ext.glowSecondary, activeTrackColor = ext.glowSecondary)
                    )

                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                if (ttsState.isSpeaking) {
                                    viewModel.stopSpeaking()
                                } else {
                                    val sample = "Hello! I am Maya, your personal AI assistant. How does my voice sound?"
                                    viewModel.container.ttsEngine.speak(sample, selectedVoiceName, selectedLocale, speed, pitch)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ext.glowSecondary),
                            modifier = Modifier.weight(1f).testTag("voice_test_button")
                        ) {
                            Icon(if (ttsState.isSpeaking) Icons.Default.Stop else Icons.Default.PlayArrow, contentDescription = null, tint = Color.White)
                            Spacer(Modifier.size(6.dp))
                            Text(if (ttsState.isSpeaking) "Stop" else "Test Voice", color = Color.White)
                        }
                        Button(
                            onClick = {
                                viewModel.saveVoiceSettings(selectedVoiceName, selectedLocale, speed, pitch, selectedEngine)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ext.glowPrimary),
                            modifier = Modifier.weight(1f).testTag("voice_save_button")
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null, tint = Color.White)
                            Spacer(Modifier.size(6.dp))
                            Text("Save", color = Color.White)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            viewModel.resetVoiceSettings()
                            selectedVoiceName = ""
                            selectedLocale = "hi-IN"
                            speed = 1.0f
                            pitch = 1.05f
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null)
                        Spacer(Modifier.size(6.dp))
                        Text("Reset Voice Settings")
                    }
                }
            }

            // Installed Engines
            if (ttsState.availableEngines.isNotEmpty()) {
                item {
                    Text("Installed TTS Engines", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ttsState.availableEngines.forEach { eng ->
                            val isSelected = eng.packageName == selectedEngine
                            MayaGlassCard(
                                onClick = {
                                    selectedEngine = eng.packageName
                                    viewModel.container.ttsEngine.initialize(eng.packageName)
                                },
                                borderColor = if (isSelected) ext.glowPrimary else ext.cardBorderSubtle
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(eng.label, style = MaterialTheme.typography.titleSmall)
                                        Text(eng.packageName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (isSelected) Icon(Icons.Default.CheckCircle, contentDescription = "Selected", tint = ext.success)
                                }
                            }
                        }
                    }
                }
            }

            // Available Voices List
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Available Voices (${displayedVoices.size})", style = MaterialTheme.typography.titleMedium)
                    FilterChip(
                        selected = onlyIndian,
                        onClick = { onlyIndian = !onlyIndian },
                        label = { Text(if (onlyIndian) "Indian Focus" else "All Locales") }
                    )
                }
                Text(
                    "Only real voices installed on your Android device TTS engine are listed.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (displayedVoices.isEmpty()) {
                item {
                    MayaGlassCard {
                        Text(
                            "No additional named voices reported by this TTS engine yet. System default locale voice will be used for Hindi/English speech.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(displayedVoices.take(40), key = { it.name }) { voice ->
                    val isSelected = selectedVoiceName == voice.name
                    MayaGlassCard(
                        onClick = {
                            selectedVoiceName = voice.name
                            selectedLocale = voice.localeTag
                        },
                        borderColor = if (isSelected) ext.glowSecondary else ext.cardBorderSubtle
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(voice.displayLabel, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${voice.localeTag} • ${voice.name}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isSelected) {
                                Icon(Icons.Default.CheckCircle, contentDescription = "Active voice", tint = ext.glowSecondary)
                            }
                        }
                    }
                }
            }
        }
    }
}
