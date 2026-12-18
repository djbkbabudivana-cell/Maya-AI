package com.babudivana.maya.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.babudivana.maya.core.MayaViewModel
import com.babudivana.maya.database.ChatMessageEntity
import com.babudivana.maya.permissions.PermissionHelper
import com.babudivana.maya.ui.components.EmptyStateView
import com.babudivana.maya.ui.components.MayaGlassCard
import com.babudivana.maya.ui.components.MayaTopBar
import com.babudivana.maya.ui.components.StatusPill
import com.babudivana.maya.ui.theme.LocalMayaColors
import com.babudivana.maya.utils.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    viewModel: MayaViewModel,
    onOpenTasks: () -> Unit = {}
) {
    val context = LocalContext.current
    val ext = LocalMayaColors.current
    val messages by viewModel.activeMessages.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val activeConvId by viewModel.activeConversationId.collectAsStateWithLifecycle()
    val isThinking by viewModel.isThinking.collectAsStateWithLifecycle()
    val streamingReply by viewModel.streamingReply.collectAsStateWithLifecycle()
    val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
    val ttsState by viewModel.ttsState.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()

    var textInput by remember { mutableStateOf("") }
    var showHistorySheet by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.startVoiceListening()
        else viewModel.postBanner("Microphone permission required for voice input.")
    }

    LaunchedEffect(messages.size, streamingReply) {
        if (messages.isNotEmpty() || streamingReply.isNotBlank()) {
            val target = (messages.size + if (streamingReply.isNotBlank()) 1 else 0 - 1).coerceAtLeast(0)
            runCatching { listState.animateScrollToItem(target) }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        MayaTopBar(
            title = "Maya Chat",
            subtitle = "${prefs.brainMode.label} • ${prefs.language.displayName}",
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (ttsState.isSpeaking) {
                        IconButton(onClick = { viewModel.stopSpeaking() }) {
                            Icon(Icons.Default.Stop, contentDescription = "Stop speaking", tint = ext.glowSecondary)
                        }
                    }
                    IconButton(
                        onClick = { showHistorySheet = true },
                        modifier = Modifier.testTag("chat_history_button")
                    ) {
                        Icon(Icons.Default.History, contentDescription = "Chat history", tint = MaterialTheme.colorScheme.onSurface)
                    }
                    IconButton(
                        onClick = { viewModel.startNewChat() },
                        modifier = Modifier.testTag("chat_new_button")
                    ) {
                        Icon(Icons.Default.AddComment, contentDescription = "New chat", tint = ext.glowPrimary)
                    }
                    IconButton(
                        onClick = { viewModel.clearActiveChat() },
                        modifier = Modifier.testTag("chat_clear_button")
                    ) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = "Clear chat", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        )

        if (messages.isEmpty() && !isThinking && streamingReply.isBlank()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    EmptyStateView(
                        icon = Icons.Default.ChatBubbleOutline,
                        title = "Hello! I am Maya",
                        subtitle = "Chat in any supported language or give device commands like 'Open YouTube and scroll down'."
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SuggestionChip("Hello Maya!") { viewModel.sendCommand("Hello Maya!") }
                        SuggestionChip("Device info") { viewModel.sendCommand("Show my device RAM and storage info") }
                    }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    ChatMessageBubble(
                        message = msg,
                        onSpeak = { viewModel.speakText(msg.content) },
                        onInspectTask = onOpenTasks
                    )
                }
                if (streamingReply.isNotBlank()) {
                    item(key = "streaming") {
                        ChatMessageBubble(
                            message = ChatMessageEntity(
                                conversationId = activeConvId ?: 0L,
                                role = "assistant",
                                content = streamingReply,
                                brainSource = "Streaming..."
                            ),
                            onSpeak = {},
                            onInspectTask = {}
                        )
                    }
                } else if (isThinking) {
                    item(key = "thinking") {
                        StatusPill(label = "Maya is thinking...", dotColor = ext.accentCyan)
                    }
                }
            }
        }

        // Bottom Composer Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f))
                .border(1.dp, ext.cardBorderSubtle)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = {
                    if (voiceState.isListening) {
                        viewModel.stopVoiceListening()
                    } else if (PermissionHelper.hasMicrophonePermission(context)) {
                        viewModel.startVoiceListening()
                    } else {
                        micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
                modifier = Modifier
                    .clip(CircleShape)
                    .background(
                        if (voiceState.isListening) ext.glowSecondary.copy(alpha = 0.25f)
                        else ext.glowPrimary.copy(alpha = 0.16f)
                    )
                    .testTag("chat_mic_button")
            ) {
                Icon(
                    imageVector = if (voiceState.isListening) Icons.Default.MicOff else Icons.Default.Mic,
                    contentDescription = "Voice input",
                    tint = if (voiceState.isListening) ext.glowSecondary else ext.glowPrimary
                )
            }

            OutlinedTextField(
                value = textInput,
                onValueChange = { textInput = it },
                placeholder = { Text("Message Maya in Hindi or English...") },
                maxLines = 3,
                shape = RoundedCornerShape(22.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ext.glowPrimary,
                    unfocusedBorderColor = ext.cardBorderSubtle
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("chat_message_input")
            )

            Button(
                onClick = {
                    val toSend = textInput.trim()
                    if (toSend.isNotBlank()) {
                        viewModel.sendCommand(toSend)
                        textInput = ""
                    }
                },
                enabled = !isThinking && textInput.isNotBlank(),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = ext.glowPrimary),
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier
                    .size(48.dp)
                    .testTag("chat_send_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = Color.White)
            }
        }
    }

    if (showHistorySheet) {
        ModalBottomSheet(onDismissRequest = { showHistorySheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Chat History", style = MaterialTheme.typography.headlineSmall)
                    Button(
                        onClick = {
                            viewModel.startNewChat()
                            showHistorySheet = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ext.glowPrimary)
                    ) {
                        Text("New Chat")
                    }
                }
                if (conversations.isEmpty()) {
                    Text("No saved conversations yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    LazyColumn(
                        modifier = Modifier.height(340.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(conversations, key = { it.id }) { conv ->
                            val isSelected = conv.id == activeConvId
                            MayaGlassCard(
                                onClick = {
                                    viewModel.selectConversation(conv.id)
                                    showHistorySheet = false
                                },
                                borderColor = if (isSelected) ext.glowSecondary else ext.cardBorderSubtle
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = conv.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${conv.messageCount} messages • ${Formatters.formatDateTime(conv.updatedAt)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { viewModel.deleteConversation(conv.id) }) {
                                        Icon(
                                            Icons.Default.DeleteOutline,
                                            contentDescription = "Delete conversation",
                                            tint = ext.errorSoft
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun SuggestionChip(label: String, onClick: () -> Unit) {
    val ext = LocalMayaColors.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(ext.glowPrimary.copy(alpha = 0.14f))
            .border(1.dp, ext.glowSecondary.copy(alpha = 0.35f), RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun ChatMessageBubble(
    message: ChatMessageEntity,
    onSpeak: () -> Unit,
    onInspectTask: () -> Unit
) {
    val ext = LocalMayaColors.current
    val isUser = message.role == "user"
    val alignment = if (isUser) Alignment.CenterEnd else Alignment.CenterStart

    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = alignment) {
        Column(
            modifier = Modifier
                .widthIn(max = 310.dp)
                .clip(
                    RoundedCornerShape(
                        topStart = 18.dp,
                        topEnd = 18.dp,
                        bottomStart = if (isUser) 18.dp else 4.dp,
                        bottomEnd = if (isUser) 4.dp else 18.dp
                    )
                )
                .background(
                    if (isUser) {
                        Brush.linearGradient(listOf(ext.glowPrimary.copy(alpha = 0.9f), ext.glowSecondary.copy(alpha = 0.85f)))
                    } else if (message.isError) {
                        Brush.linearGradient(listOf(ext.errorSoft.copy(alpha = 0.22f), ext.errorSoft.copy(alpha = 0.12f)))
                    } else {
                        Brush.linearGradient(
                            listOf(
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.92f),
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.95f)
                            )
                        )
                    }
                )
                .border(
                    width = 1.dp,
                    color = when {
                        isUser -> Color.White.copy(alpha = 0.18f)
                        message.isError -> ext.errorSoft.copy(alpha = 0.5f)
                        else -> ext.cardBorderSubtle
                    },
                    shape = RoundedCornerShape(
                        topStart = 18.dp,
                        topEnd = 18.dp,
                        bottomStart = if (isUser) 18.dp else 4.dp,
                        bottomEnd = if (isUser) 4.dp else 18.dp
                    )
                )
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            if (!isUser) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "MAYA • ${message.brainSource}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (message.isError) ext.errorSoft else ext.glowSecondary
                    )
                }
                Spacer(Modifier.height(4.dp))
            }

            Text(
                text = message.content,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isUser) Color.White else MaterialTheme.colorScheme.onSurface
            )

            if (message.taskId != null && !isUser) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.background.copy(alpha = 0.45f))
                        .clickable(onClick = onInspectTask)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (message.taskStatus == "COMPLETED") Icons.Default.Verified else Icons.Default.WarningAmber,
                        contentDescription = null,
                        tint = if (message.taskStatus == "COMPLETED") ext.success else ext.warning,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "${message.taskId} • ${message.taskStatus ?: "LOGGED"}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Spacer(Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = Formatters.formatTime(message.timestamp),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isUser) Color.White.copy(alpha = 0.72f) else MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!isUser && !message.isError) {
                    IconButton(
                        onClick = onSpeak,
                        modifier = Modifier.testTag("chat_speak_reply_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.VolumeUp,
                            contentDescription = "Speak reply",
                            tint = ext.glowPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
