package com.babudivana.maya.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.babudivana.maya.core.MayaViewModel
import com.babudivana.maya.database.RecordingEntity
import com.babudivana.maya.permissions.PermissionHelper
import com.babudivana.maya.ui.components.EmptyStateView
import com.babudivana.maya.ui.components.LiveWaveformBars
import com.babudivana.maya.ui.components.MayaGlassCard
import com.babudivana.maya.ui.components.MayaTopBar
import com.babudivana.maya.ui.components.StatusPill
import com.babudivana.maya.ui.theme.LocalMayaColors
import com.babudivana.maya.utils.Formatters

@Composable
fun RecordingScreen(
    viewModel: MayaViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val ext = LocalMayaColors.current
    val recorder by viewModel.recorderState.collectAsStateWithLifecycle()
    val recordings by viewModel.recordings.collectAsStateWithLifecycle()

    var titleInput by remember { mutableStateOf("") }
    var infoTarget by remember { mutableStateOf<RecordingEntity?>(null) }

    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.startAudioRecording(titleInput)
            titleInput = ""
        } else {
            viewModel.postBanner("Microphone permission is required for recording.")
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        MayaTopBar(
            title = "Audio Recording Studio",
            subtitle = "User-initiated • Saved privately on device",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                MayaGlassCard(
                    borderColor = if (recorder.isRecording) ext.errorSoft.copy(alpha = 0.65f) else ext.glowPrimary.copy(alpha = 0.4f)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StatusPill(
                            label = when {
                                recorder.isRecording && recorder.isPaused -> "RECORDING PAUSED"
                                recorder.isRecording -> "RECORDING LIVE"
                                else -> "READY TO RECORD"
                            },
                            dotColor = when {
                                recorder.isRecording && !recorder.isPaused -> ext.errorSoft
                                recorder.isPaused -> ext.warning
                                else -> ext.success
                            }
                        )

                        Text(
                            text = Formatters.formatDuration(recorder.elapsedMs),
                            style = MaterialTheme.typography.displayLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        LiveWaveformBars(
                            isActive = recorder.isRecording && !recorder.isPaused,
                            samples = recorder.amplitudes,
                            barCount = 30
                        )

                        if (!recorder.isRecording) {
                            OutlinedTextField(
                                value = titleInput,
                                onValueChange = { titleInput = it },
                                label = { Text("Optional Recording Title") },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!recorder.isRecording) {
                                Button(
                                    onClick = {
                                        if (PermissionHelper.hasMicrophonePermission(context)) {
                                            viewModel.startAudioRecording(titleInput)
                                            titleInput = ""
                                        } else {
                                            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = ext.errorSoft),
                                    shape = CircleShape,
                                    modifier = Modifier.height(52.dp).testTag("record_start_button")
                                ) {
                                    Icon(Icons.Default.FiberManualRecord, contentDescription = null, tint = Color.White)
                                    Spacer(Modifier.size(8.dp))
                                    Text("Start Recording", color = Color.White)
                                }
                            } else {
                                Button(
                                    onClick = {
                                        if (recorder.isPaused) viewModel.resumeAudioRecording()
                                        else viewModel.pauseAudioRecording()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = ext.warning),
                                    modifier = Modifier.height(50.dp).testTag("record_pause_resume_button")
                                ) {
                                    Icon(
                                        if (recorder.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                        contentDescription = null,
                                        tint = Color.Black
                                    )
                                    Spacer(Modifier.size(6.dp))
                                    Text(if (recorder.isPaused) "Resume" else "Pause", color = Color.Black)
                                }
                                Button(
                                    onClick = { viewModel.stopAndSaveAudioRecording() },
                                    colors = ButtonDefaults.buttonColors(containerColor = ext.glowPrimary),
                                    modifier = Modifier.height(50.dp).testTag("record_stop_button")
                                ) {
                                    Icon(Icons.Default.Stop, contentDescription = null, tint = Color.White)
                                    Spacer(Modifier.size(6.dp))
                                    Text("Stop & Save", color = Color.White)
                                }
                            }
                        }

                        if (!recorder.errorMessage.isNullOrBlank()) {
                            Text(recorder.errorMessage.orEmpty(), color = ext.errorSoft, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            item {
                Text("Saved Recordings (${recordings.size})", style = MaterialTheme.typography.titleMedium)
            }

            if (recordings.isEmpty()) {
                item {
                    EmptyStateView(
                        icon = Icons.Default.GraphicEq,
                        title = "No Recordings Yet",
                        subtitle = "Record voice notes safely with clear live indication. Files stay inside Maya's private storage."
                    )
                }
            } else {
                items(recordings, key = { it.id }) { rec ->
                    val isPlaying = recorder.playingPath == rec.filePath
                    MayaGlassCard(
                        borderColor = if (isPlaying) ext.glowSecondary else ext.cardBorderSubtle
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(ext.glowPrimary.copy(alpha = 0.2f))
                                    .border(1.dp, ext.glowSecondary.copy(alpha = 0.5f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                IconButton(onClick = { viewModel.toggleRecordingPlayback(rec) }) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Default.Stop else Icons.Default.PlayArrow,
                                        contentDescription = if (isPlaying) "Stop playback" else "Play recording",
                                        tint = ext.glowSecondary
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rec.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${Formatters.formatDuration(rec.durationMs)} • ${Formatters.formatFileSize(rec.fileSizeBytes)} • ${Formatters.formatDateTime(rec.createdAt)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { infoTarget = rec }) {
                                Icon(Icons.Default.Info, contentDescription = "Recording info", tint = ext.accentCyan)
                            }
                            IconButton(onClick = { viewModel.deleteRecording(rec) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete recording", tint = ext.errorSoft)
                            }
                        }
                        if (isPlaying && recorder.playbackDurationMs > 0L) {
                            Spacer(Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = {
                                    (recorder.playbackProgressMs.toFloat() / recorder.playbackDurationMs.toFloat()).coerceIn(0f, 1f)
                                },
                                modifier = Modifier.fillMaxWidth(),
                                color = ext.glowSecondary
                            )
                        }
                    }
                }
            }
        }
    }

    infoTarget?.let { rec ->
        AlertDialog(
            onDismissRequest = { infoTarget = null },
            title = { Text("Recording Details") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Title: ${rec.title}")
                    Text("Duration: ${Formatters.formatDuration(rec.durationMs)}")
                    Text("Size: ${Formatters.formatFileSize(rec.fileSizeBytes)}")
                    Text("Created: ${Formatters.formatDateTime(rec.createdAt)}")
                    Text("Format: AAC / MPEG-4 (.m4a)")
                    Text("Storage: App-private encrypted sandbox")
                }
            },
            confirmButton = {
                TextButton(onClick = { infoTarget = null }) { Text("Close") }
            }
        )
    }
}
