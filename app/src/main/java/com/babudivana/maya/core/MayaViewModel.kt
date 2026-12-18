package com.babudivana.maya.core

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.babudivana.maya.database.ChatMessageEntity
import com.babudivana.maya.database.ConversationEntity
import com.babudivana.maya.database.MemoryEntity
import com.babudivana.maya.database.ProfileEntity
import com.babudivana.maya.database.RecordingEntity
import com.babudivana.maya.database.TaskRecordEntity
import android.content.Intent
import com.babudivana.maya.device.accessibility.MayaAccessibilityService
import com.babudivana.maya.device.actions.DeviceActionResult
import com.babudivana.maya.device.actions.InstalledAppInfo
import com.babudivana.maya.device.admin.MayaDeviceAdminReceiver
import com.babudivana.maya.permissions.PermissionHelper
import com.babudivana.maya.permissions.PermissionSnapshot
import com.babudivana.maya.voice.service.AlwaysOnStatus
import com.babudivana.maya.voice.service.MayaAlwaysOnVoiceService
import com.babudivana.maya.settings.AppLanguage
import com.babudivana.maya.settings.BrainMode
import com.babudivana.maya.settings.MayaPreferences
import com.babudivana.maya.settings.ThemeVariant
import com.babudivana.maya.verification.PlannedAction
import com.babudivana.maya.verification.TaskStatus
import com.babudivana.maya.verification.TaskVerificationReport
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PendingConfirmation(
    val command: String,
    val brainSource: String,
    val actions: List<PlannedAction>
)

data class AiTestResult(
    val isTesting: Boolean = false,
    val reply: String? = null,
    val latencyMs: Long = 0L,
    val error: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class MayaViewModel(val container: MayaContainer) : ViewModel() {

    val preferences: StateFlow<MayaPreferences> = container.settingsStore.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MayaPreferences())

    val conversations: StateFlow<List<ConversationEntity>> = container.chatRepository.conversations
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeConversationId = MutableStateFlow<Long?>(null)

    val activeMessages: StateFlow<List<ChatMessageEntity>> = activeConversationId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else container.chatRepository.observeMessages(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val memories: StateFlow<List<MemoryEntity>> = container.memoryRepository.allMemories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val tasks: StateFlow<List<TaskRecordEntity>> = container.taskRepository.allTasks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val latestTask: StateFlow<TaskRecordEntity?> = container.taskRepository.latestTask
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val recordings: StateFlow<List<RecordingEntity>> = container.recordingRepository.allRecordings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val profile: StateFlow<ProfileEntity?> = container.profileRepository.profile
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val voiceState = container.voiceRecognition.state
    val ttsState = container.ttsEngine.state
    val recorderState = container.audioRecorder.state
    val accessibilityConnected = MayaAccessibilityService.isConnected
    val activeForegroundPackage = MayaAccessibilityService.activePackage
    val alwaysOnState = MayaAlwaysOnVoiceService.state
    val deviceAdminActive = MayaDeviceAdminReceiver.isAdminActive

    private val _isThinking = MutableStateFlow(false)
    val isThinking: StateFlow<Boolean> = _isThinking.asStateFlow()

    private val _streamingReply = MutableStateFlow("")
    val streamingReply: StateFlow<String> = _streamingReply.asStateFlow()

    private val _lastVerificationReport = MutableStateFlow<TaskVerificationReport?>(null)
    val lastVerificationReport: StateFlow<TaskVerificationReport?> = _lastVerificationReport.asStateFlow()

    private val _pendingConfirmation = MutableStateFlow<PendingConfirmation?>(null)
    val pendingConfirmation: StateFlow<PendingConfirmation?> = _pendingConfirmation.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _permissions = MutableStateFlow(PermissionHelper.snapshot(container.appContext))
    val permissions: StateFlow<PermissionSnapshot> = _permissions.asStateFlow()

    private val _deviceReport = MutableStateFlow(DeviceInfoHelper.inspectDevice(container.appContext))
    val deviceReport: StateFlow<DeviceHardwareReport> = _deviceReport.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _cacheBytes = MutableStateFlow(0L)
    val cacheBytes: StateFlow<Long> = _cacheBytes.asStateFlow()

    private val _aiTestResult = MutableStateFlow(AiTestResult())
    val aiTestResult: StateFlow<AiTestResult> = _aiTestResult.asStateFlow()

    private val _authUser = MutableStateFlow<com.babudivana.maya.auth.MayaAuthUser?>(null)
    val authUser: StateFlow<com.babudivana.maya.auth.MayaAuthUser?> = _authUser.asStateFlow()

    fun setAuthenticatedUser(user: com.google.firebase.auth.FirebaseUser?) {
        _authUser.value = user?.let {
            com.babudivana.maya.auth.MayaAuthUser(
                uid = it.uid,
                displayName = it.displayName.orEmpty().ifBlank { it.email.orEmpty().substringBefore("@").ifBlank { "Maya User" } },
                email = it.email.orEmpty(),
                photoUrl = it.photoUrl?.toString()
            )
        }
        if (user != null) {
            viewModelScope.launch {
                val existing = container.profileRepository.getOnce()
                if (existing.fullName.isBlank() || existing.email.isBlank()) {
                    container.profileRepository.save(
                        existing.copy(
                            fullName = existing.fullName.ifBlank { user.displayName.orEmpty() },
                            email = existing.email.ifBlank { user.email.orEmpty() }
                        )
                    )
                }
            }
        }
    }

    fun signOut(credentialManager: androidx.credentials.CredentialManager, onDone: () -> Unit = {}) {
        container.authManager.signOut(credentialManager, viewModelScope) {
            _authUser.value = null
            _statusBanner.value = "Signed out securely."
            onDone()
        }
    }

    fun deleteAccount(credentialManager: androidx.credentials.CredentialManager, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val res = container.authManager.deleteAccount(credentialManager)
            res.onSuccess {
                _authUser.value = null
                _statusBanner.value = "Account deleted."
            }.onFailure { err ->
                _statusBanner.value = "Account deletion failed: ${err.localizedMessage ?: "Please re-login and try again."}"
            }
            onResult(res)
        }
    }

    init {
        refreshSystemStatus()
        viewModelScope.launch {
            ensureActiveConversation()
        }
    }

    fun refreshSystemStatus() {
        _permissions.value = PermissionHelper.snapshot(container.appContext)
        _deviceReport.value = DeviceInfoHelper.inspectDevice(container.appContext)
        _cacheBytes.value = DeviceInfoHelper.getCacheSizeBytes(container.appContext)
        viewModelScope.launch(Dispatchers.IO) {
            _installedApps.value = container.deviceController.getInstalledLaunchableApps()
        }
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun postBanner(message: String) {
        _statusBanner.value = message
    }

    suspend fun ensureActiveConversation(): Long {
        activeConversationId.value?.let { return it }
        val existing = conversations.value.firstOrNull()
        if (existing != null) {
            activeConversationId.value = existing.id
            return existing.id
        }
        val newId = container.chatRepository.createConversation("Maya Chat")
        activeConversationId.value = newId
        return newId
    }

    fun startNewChat() {
        viewModelScope.launch {
            val newId = container.chatRepository.createConversation("New Chat")
            activeConversationId.value = newId
            _streamingReply.value = ""
        }
    }

    fun selectConversation(id: Long) {
        activeConversationId.value = id
    }

    fun clearActiveChat() {
        viewModelScope.launch {
            val id = ensureActiveConversation()
            container.chatRepository.clearConversation(id)
            _streamingReply.value = ""
            _statusBanner.value = "Chat cleared."
        }
    }

    fun deleteConversation(id: Long) {
        viewModelScope.launch {
            container.chatRepository.deleteConversation(id)
            if (activeConversationId.value == id) {
                activeConversationId.value = null
                ensureActiveConversation()
            }
        }
    }

    fun sendCommand(rawCommand: String, speakReplyOverride: Boolean? = null) {
        val command = rawCommand.trim()
        if (command.isBlank() || _isThinking.value) return

        viewModelScope.launch {
            _isThinking.value = true
            _streamingReply.value = ""
            val convId = ensureActiveConversation()
            val prefs = preferences.value
            val userProfile = profile.value

            try {
                container.chatRepository.addMessage(
                    conversationId = convId,
                    role = "user",
                    content = command,
                    brainSource = "User"
                )

                val history = container.chatRepository.getMessagesOnce(convId)
                val allMemories = container.memoryRepository.getAllOnce()

                val routed = container.brainRouter.process(
                    command = command,
                    history = history.dropLast(1),
                    memories = allMemories,
                    prefs = prefs,
                    userName = userProfile?.nickname?.ifBlank { userProfile.fullName }.orEmpty(),
                    onStreamingChunk = { partial -> _streamingReply.value = partial }
                )

                // Save memory candidate if triggered
                routed.saveMemoryCandidate?.let { (title, content) ->
                    container.memoryRepository.saveMemory(title = title, content = content, category = "Personal")
                }

                // Execute & verify device actions if planned
                val report = if (routed.actions.isNotEmpty()) {
                    if (prefs.confirmDeviceActions) {
                        _pendingConfirmation.value = PendingConfirmation(
                            command = command,
                            brainSource = routed.route.label,
                            actions = routed.actions
                        )
                        container.taskEngine.executePlan(
                            command = command,
                            plannedActions = routed.actions,
                            brainSource = routed.route.label,
                            language = prefs.language,
                            requireConfirmation = true
                        )
                    } else {
                        container.taskEngine.executePlan(
                            command = command,
                            plannedActions = routed.actions,
                            brainSource = routed.route.label,
                            language = prefs.language
                        )
                    }
                } else null

                if (report != null) {
                    _lastVerificationReport.value = report
                }

                val finalReply = if (report != null) {
                    "${routed.replyText}\n\n${report.summary}"
                } else {
                    routed.replyText
                }

                _streamingReply.value = ""
                container.chatRepository.addMessage(
                    conversationId = convId,
                    role = "assistant",
                    content = finalReply,
                    brainSource = routed.route.label,
                    taskId = report?.taskId,
                    taskStatus = report?.status?.code,
                    isError = routed.isError
                )

                val shouldSpeak = speakReplyOverride ?: prefs.autoSpeakReplies
                if (shouldSpeak && !routed.isError) {
                    speakText(finalReply)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _streamingReply.value = ""
                val msg = "Error: ${e.localizedMessage ?: "Unexpected error."}"
                container.chatRepository.addMessage(
                    conversationId = convId,
                    role = "assistant",
                    content = msg,
                    brainSource = "System",
                    isError = true
                )
            } finally {
                _isThinking.value = false
                refreshSystemStatus()
            }
        }
    }

    fun confirmPendingTask() {
        val pending = _pendingConfirmation.value ?: return
        _pendingConfirmation.value = null
        viewModelScope.launch {
            val prefs = preferences.value
            val report = container.taskEngine.executePlan(
                command = pending.command,
                plannedActions = pending.actions,
                brainSource = pending.brainSource,
                language = prefs.language,
                requireConfirmation = false
            )
            _lastVerificationReport.value = report
            val convId = ensureActiveConversation()
            container.chatRepository.addMessage(
                conversationId = convId,
                role = "assistant",
                content = report.summary,
                brainSource = pending.brainSource,
                taskId = report.taskId,
                taskStatus = report.status.code
            )
            if (prefs.autoSpeakReplies) speakText(report.summary)
        }
    }

    fun cancelPendingTask() {
        val pending = _pendingConfirmation.value ?: return
        _pendingConfirmation.value = null
        _statusBanner.value = "Action cancelled by user."
    }

    // Voice & TTS
    fun startVoiceListening() {
        val locale = preferences.value.language.sttLocale
        container.voiceRecognition.startListening(localeTag = locale) { recognized ->
            sendCommand(recognized)
        }
    }

    fun stopVoiceListening() {
        container.voiceRecognition.stopListening()
    }

    fun speakText(text: String) {
        val prefs = preferences.value
        container.ttsEngine.speak(
            text = text,
            voiceName = prefs.voiceName,
            localeTag = prefs.voiceLocale,
            speed = prefs.voiceSpeed,
            pitch = prefs.voicePitch
        )
    }

    fun stopSpeaking() {
        container.ttsEngine.stop()
    }

    fun saveVoiceSettings(voiceName: String, localeTag: String, speed: Float, pitch: Float, enginePkg: String) {
        viewModelScope.launch {
            val prevEngine = preferences.value.ttsEnginePackage
            container.settingsStore.updateVoiceSettings(voiceName, localeTag, speed, pitch, enginePkg)
            if (enginePkg.isNotBlank() && enginePkg != prevEngine) {
                container.ttsEngine.initialize(enginePkg)
            }
            _statusBanner.value = "Voice profile saved."
        }
    }

    fun resetVoiceSettings() {
        viewModelScope.launch {
            container.settingsStore.resetVoiceSettings()
            container.ttsEngine.initialize(null)
            _statusBanner.value = "Voice settings reset to default."
        }
    }

    // Recording Studio
    fun startAudioRecording(title: String = "") {
        container.audioRecorder.startRecording(title)
    }

    fun pauseAudioRecording() = container.audioRecorder.pauseRecording()

    fun resumeAudioRecording() = container.audioRecorder.resumeRecording()

    fun stopAndSaveAudioRecording() {
        val meta = container.audioRecorder.stopRecording() ?: return
        viewModelScope.launch {
            container.recordingRepository.saveRecording(
                RecordingEntity(
                    title = meta.title,
                    filePath = meta.filePath,
                    durationMs = meta.durationMs,
                    fileSizeBytes = meta.fileSizeBytes
                )
            )
            _statusBanner.value = "Recording saved: ${meta.title}"
        }
    }

    fun toggleRecordingPlayback(recording: RecordingEntity) {
        container.audioRecorder.togglePlayback(recording.filePath)
    }

    fun deleteRecording(recording: RecordingEntity) {
        viewModelScope.launch {
            if (recorderState.value.playingPath == recording.filePath) {
                container.audioRecorder.stopPlayback()
            }
            container.recordingRepository.deleteRecording(recording)
            _statusBanner.value = "Recording deleted."
        }
    }

    // Memory CRUD
    fun saveMemory(title: String, content: String, category: String, isImportant: Boolean) {
        if (title.isBlank() || content.isBlank()) return
        viewModelScope.launch {
            container.memoryRepository.saveMemory(title, content, category, isImportant)
            _statusBanner.value = "Memory saved."
        }
    }

    fun updateMemory(memory: MemoryEntity) {
        viewModelScope.launch {
            container.memoryRepository.updateMemory(memory)
            _statusBanner.value = "Memory updated."
        }
    }

    fun deleteMemory(memory: MemoryEntity) {
        viewModelScope.launch {
            container.memoryRepository.deleteMemory(memory)
            _statusBanner.value = "Memory deleted."
        }
    }

    // Direct Device Control Actions
    fun runDeviceAction(label: String, action: suspend () -> DeviceActionResult) {
        viewModelScope.launch {
            val result = action()
            _statusBanner.value = if (result.verified) "Verified: ${result.detail}" else result.detail
            val status = when {
                result.verified -> TaskStatus.COMPLETED
                result.needsPermission -> TaskStatus.WAITING_PERMISSION
                else -> TaskStatus.FAILED
            }
            _lastVerificationReport.value = container.taskEngine.executePlan(
                command = "Device Control: $label",
                plannedActions = emptyList(),
                brainSource = "Native Device",
                language = preferences.value.language
            ).copy(
                status = status,
                summary = result.detail,
                errors = if (result.verified) emptyList() else listOf(result.detail)
            )
            refreshSystemStatus()
        }
    }

    fun launchApp(app: InstalledAppInfo) {
        runDeviceAction("Open ${app.label}") {
            container.deviceController.openAppByPackage(app.packageName, app.label)
        }
    }

    // Profile
    fun saveProfile(profileEntity: ProfileEntity) {
        viewModelScope.launch {
            container.profileRepository.save(profileEntity)
            _statusBanner.value = "Profile saved securely on device."
        }
    }

    // Settings
    fun setLanguage(lang: AppLanguage) = viewModelScope.launch { container.settingsStore.updateLanguage(lang) }
    fun setBrainMode(mode: BrainMode) = viewModelScope.launch { container.settingsStore.updateBrainMode(mode) }
    fun setTheme(variant: ThemeVariant) = viewModelScope.launch { container.settingsStore.updateTheme(variant) }
    fun setAutoSpeak(enabled: Boolean) = viewModelScope.launch { container.settingsStore.updateAutoSpeak(enabled) }
    fun setNotifications(enabled: Boolean) = viewModelScope.launch { container.settingsStore.updateNotifications(enabled) }
    fun setHaptics(enabled: Boolean) = viewModelScope.launch { container.settingsStore.updateHaptics(enabled) }
    fun setWakeGreeting(enabled: Boolean) = viewModelScope.launch { container.settingsStore.updateWakeGreeting(enabled) }
    fun setConfirmActions(enabled: Boolean) = viewModelScope.launch { container.settingsStore.updateConfirmActions(enabled) }
    fun setOnlineModel(model: String) = viewModelScope.launch { container.settingsStore.updateOnlineModel(model) }
    fun setPersonalityNote(note: String) = viewModelScope.launch { container.settingsStore.updatePersonalityNote(note) }
    fun setAlwaysOnEnabled(enabled: Boolean) = viewModelScope.launch { container.settingsStore.updateAlwaysOnEnabled(enabled) }
    fun setWakePhrase(phrase: String) = viewModelScope.launch {
        container.settingsStore.updateWakePhrase(phrase)
        _statusBanner.value = "Wake phrase updated to \"${phrase.trim().ifBlank { "Hey Maya" }}\"."
    }
    fun setLockScreenAssist(enabled: Boolean) = viewModelScope.launch { container.settingsStore.updateLockScreenAssist(enabled) }

    // Always-On Foreground Voice Service Controls
    fun startAlwaysOnService() {
        val ctx = container.appContext
        if (!PermissionHelper.hasMicrophonePermission(ctx)) {
            _statusBanner.value = "Microphone permission is required to enable Always-On Voice Mode."
            return
        }
        viewModelScope.launch {
            container.settingsStore.updateAlwaysOnEnabled(true)
            MayaAlwaysOnVoiceService.start(ctx)
            _statusBanner.value = "Always-On Voice service starting..."
            refreshSystemStatus()
        }
    }

    fun stopAlwaysOnService() {
        val ctx = container.appContext
        viewModelScope.launch {
            container.settingsStore.updateAlwaysOnEnabled(false)
            MayaAlwaysOnVoiceService.stop(ctx)
            _statusBanner.value = "Always-On Voice stopped."
            refreshSystemStatus()
        }
    }

    fun testWakePhrase() {
        val ctx = container.appContext
        if (alwaysOnState.value.status == AlwaysOnStatus.ACTIVE) {
            val intent = Intent(ctx, MayaAlwaysOnVoiceService::class.java).apply {
                action = MayaAlwaysOnVoiceService.ACTION_SIMULATE_WAKE
            }
            runCatching { ctx.startService(intent) }
                .onSuccess { _statusBanner.value = "Wake phrase test triggered in active service." }
                .onFailure { speakText("Yes, I am here. How can I help you?") }
        } else {
            speakText("Yes, I am here. How can I help you?")
            _statusBanner.value = "Wake response preview played (Always-On service is currently inactive)."
        }
    }

    fun toggleFlashlight(): Boolean {
        val target = !container.deviceController.isTorchOn
        runDeviceAction(if (target) "Flashlight ON" else "Flashlight OFF") {
            container.deviceController.setFlashlight(target)
        }
        return target
    }

    fun resetPreferences() = viewModelScope.launch {
        container.settingsStore.resetAllPreferences()
        _statusBanner.value = "Preferences reset to defaults."
    }

    fun clearCache() {
        val ok = DeviceInfoHelper.clearAppCache(container.appContext)
        refreshSystemStatus()
        _statusBanner.value = if (ok) "App cache cleared." else "Could not clear cache."
    }

    fun deleteTask(id: String) = viewModelScope.launch { container.taskRepository.deleteTask(id) }
    fun clearAllTasks() = viewModelScope.launch {
        container.taskRepository.clearAll()
        _statusBanner.value = "Task history cleared."
    }

    // AI Brain Live Test
    fun testOnlineBrain(prompt: String) {
        if (prompt.isBlank()) return
        viewModelScope.launch {
            _aiTestResult.value = AiTestResult(isTesting = true)
            try {
                val (reply, elapsed) = container.onlineBrain.testConnection(prompt)
                _aiTestResult.value = AiTestResult(isTesting = false, reply = reply, latencyMs = elapsed)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiTestResult.value = AiTestResult(
                    isTesting = false,
                    error = e.localizedMessage ?: "Failed to reach Firebase AI Logic."
                )
            }
        }
    }

    // Backup & Restore via SAF URI
    fun exportBackupToUri(uri: Uri) {
        viewModelScope.launch {
            val res = container.backupManager.writeBackupToUri(container.appContext, uri)
            res.onSuccess { summary ->
                _statusBanner.value = "Backup saved: ${summary.memoriesCount} memories, ${summary.conversationsCount} chats, ${summary.tasksCount} tasks."
            }.onFailure { err ->
                _statusBanner.value = "Backup failed: ${err.localizedMessage}"
            }
        }
    }

    fun restoreBackupFromUri(uri: Uri) {
        viewModelScope.launch {
            val res = container.backupManager.restoreBackupFromUri(container.appContext, uri)
            res.onSuccess { summary ->
                _statusBanner.value = "Restored ${summary.memoriesCount} memories, ${summary.conversationsCount} chats, ${summary.tasksCount} tasks."
            }.onFailure { err ->
                _statusBanner.value = "Restore failed: ${err.localizedMessage}"
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        container.voiceRecognition.destroy()
        container.ttsEngine.shutdown()
        container.audioRecorder.release()
    }

    class Factory(private val container: MayaContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MayaViewModel(container) as T
        }
    }
}
