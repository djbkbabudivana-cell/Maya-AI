package com.babudivana.maya.voice.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.core.app.NotificationCompat
import com.babudivana.maya.core.MayaContainer
import com.babudivana.maya.permissions.PermissionHelper
import com.babudivana.maya.settings.MayaPreferences
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

enum class AlwaysOnStatus(val label: String) {
    ACTIVE("Active"),
    INACTIVE("Inactive"),
    PERMISSION_REQUIRED("Permission Required"),
    SERVICE_INTERRUPTED("Service Interrupted"),
    MICROPHONE_UNAVAILABLE("Microphone Unavailable")
}

data class AlwaysOnServiceState(
    val status: AlwaysOnStatus = AlwaysOnStatus.INACTIVE,
    val isListeningForWake: Boolean = false,
    val isListeningForCommand: Boolean = false,
    val isProcessing: Boolean = false,
    val wakePhrase: String = "Hey Maya",
    val lastHeardText: String = "",
    val lastResponseText: String = "",
    val lastWakeDetectedAtMs: Long = 0L,
    val errorDetail: String? = null
)

class MayaAlwaysOnVoiceService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())

    private lateinit var container: MayaContainer
    private var recognizer: SpeechRecognizer? = null
    private var awaitingCommand: Boolean = false
    private var isStoppedByUser: Boolean = false
    private var currentPrefs: MayaPreferences = MayaPreferences()

    private val restartRunnable = Runnable {
        if (!isStoppedByUser && !awaitingCommand) {
            startLocalListeningCycle(forCommand = false)
        }
    }

    override fun onCreate() {
        super.onCreate()
        container = MayaContainer(applicationContext)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopGracefully()
                return START_NOT_STICKY
            }
            ACTION_SIMULATE_WAKE -> {
                handleWakePhraseTriggered(isSimulated = true)
                return START_STICKY
            }
        }

        if (!PermissionHelper.hasMicrophonePermission(this)) {
            _state.value = _state.value.copy(
                status = AlwaysOnStatus.PERMISSION_REQUIRED,
                errorDetail = "Microphone permission (RECORD_AUDIO) is required for Always-On Voice Mode."
            )
            stopSelf()
            return START_NOT_STICKY
        }

        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            _state.value = _state.value.copy(
                status = AlwaysOnStatus.MICROPHONE_UNAVAILABLE,
                errorDetail = "On-device Speech Recognition service is unavailable."
            )
            stopSelf()
            return START_NOT_STICKY
        }

        isStoppedByUser = false
        val notification = buildNotification("Listening for \"Hey Maya\" • Mic active")
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        }.onFailure { e ->
            Log.e(TAG, "Failed to start microphone foreground service", e)
            _state.value = _state.value.copy(
                status = AlwaysOnStatus.SERVICE_INTERRUPTED,
                errorDetail = "Android blocked microphone foreground service start: ${e.localizedMessage}"
            )
            stopSelf()
            return START_NOT_STICKY
        }

        serviceScope.launch {
            currentPrefs = container.settingsStore.preferencesFlow.first()
            _state.value = _state.value.copy(
                status = AlwaysOnStatus.ACTIVE,
                wakePhrase = currentPrefs.wakePhrase,
                errorDetail = null
            )
            startLocalListeningCycle(forCommand = false)
        }

        return START_STICKY
    }

    private fun startLocalListeningCycle(forCommand: Boolean) {
        if (isStoppedByUser) return
        mainHandler.post {
            destroyRecognizer()
            if (!PermissionHelper.hasMicrophonePermission(this)) {
                _state.value = _state.value.copy(status = AlwaysOnStatus.PERMISSION_REQUIRED)
                stopGracefully()
                return@post
            }

            awaitingCommand = forCommand
            _state.value = _state.value.copy(
                status = AlwaysOnStatus.ACTIVE,
                isListeningForWake = !forCommand,
                isListeningForCommand = forCommand,
                errorDetail = null
            )
            updateNotification(
                if (forCommand) "Maya is listening for your command..."
                else "Listening for \"${currentPrefs.wakePhrase}\" • Local wake check"
            )

            runCatching {
                val sr = SpeechRecognizer.createSpeechRecognizer(this)
                sr.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {}
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() {}

                    override fun onError(error: Int) {
                        if (isStoppedByUser) return
                        when (error) {
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                                _state.value = _state.value.copy(
                                    status = AlwaysOnStatus.PERMISSION_REQUIRED,
                                    errorDetail = "Microphone permission revoked."
                                )
                                stopGracefully()
                            }
                            SpeechRecognizer.ERROR_AUDIO -> {
                                _state.value = _state.value.copy(
                                    status = AlwaysOnStatus.MICROPHONE_UNAVAILABLE,
                                    errorDetail = "Microphone is busy or used by another app."
                                )
                                scheduleRestart(3500L)
                            }
                            else -> {
                                // Normal timeout / no match — keep local wake listening alive without cloud streaming
                                awaitingCommand = false
                                scheduleRestart(650L)
                            }
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        if (isStoppedByUser) return
                        val text = results
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            .orEmpty()
                            .trim()

                        if (text.isNotBlank()) {
                            _state.value = _state.value.copy(lastHeardText = text)
                        }

                        if (!awaitingCommand) {
                            if (matchesWakePhrase(text, currentPrefs.wakePhrase)) {
                                val trailingCmd = stripWakePhrase(text, currentPrefs.wakePhrase)
                                if (trailingCmd.length >= 4) {
                                    processCommandViaHybridBrain(trailingCmd)
                                } else {
                                    handleWakePhraseTriggered(isSimulated = false)
                                }
                            } else {
                                scheduleRestart(500L)
                            }
                        } else {
                            awaitingCommand = false
                            if (text.isNotBlank()) {
                                processCommandViaHybridBrain(text)
                            } else {
                                scheduleRestart(600L)
                            }
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val partial = partialResults
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            .orEmpty()
                        if (!awaitingCommand && matchesWakePhrase(partial, currentPrefs.wakePhrase)) {
                            // Local wake phrase spotted early
                            _state.value = _state.value.copy(lastHeardText = partial)
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
                recognizer = sr

                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, currentPrefs.language.sttLocale)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                }
                sr.startListening(intent)
            }.onFailure { e ->
                _state.value = _state.value.copy(
                    status = AlwaysOnStatus.SERVICE_INTERRUPTED,
                    errorDetail = "Speech listener error: ${e.localizedMessage}"
                )
                scheduleRestart(2500L)
            }
        }
    }

    private fun handleWakePhraseTriggered(isSimulated: Boolean) {
        val greeting = "Yes, I am here. How can I help you?"
        _state.value = _state.value.copy(
            lastWakeDetectedAtMs = System.currentTimeMillis(),
            lastResponseText = greeting
        )
        acquireShortWakeLock()
        updateNotification("Wake detected! Saying greeting...")
        container.ttsEngine.speak(
            text = greeting,
            voiceName = currentPrefs.voiceName,
            localeTag = currentPrefs.voiceLocale,
            speed = currentPrefs.voiceSpeed,
            pitch = currentPrefs.voicePitch
        )
        if (!isSimulated) {
            mainHandler.postDelayed({ startLocalListeningCycle(forCommand = true) }, 1900L)
        }
    }

    private fun processCommandViaHybridBrain(command: String) {
        serviceScope.launch {
            _state.value = _state.value.copy(isProcessing = true, isListeningForWake = false, isListeningForCommand = false)
            acquireShortWakeLock()
            updateNotification("Processing: ${command.take(40)}")

            val locked = PermissionHelper.isDeviceLocked(this@MayaAlwaysOnVoiceService)
            if (locked && !currentPrefs.lockScreenAssistEnabled) {
                val msg = "Lock screen assistant is disabled in settings. Please unlock your phone."
                speakAndResume(msg)
                return@launch
            }

            // Lock-screen privacy guard: block private messages, memories, account info when locked
            if (locked && isSensitiveLockScreenRequest(command)) {
                val msg = "For your security, please unlock your phone first."
                speakAndResume(msg)
                return@launch
            }

            val prefs = container.settingsStore.preferencesFlow.first()
            currentPrefs = prefs
            val memories = if (locked) emptyList() else container.memoryRepository.getAllOnce()
            val routed = container.brainRouter.process(
                command = command,
                history = emptyList(),
                memories = memories,
                prefs = prefs
            )

            val responseText = if (routed.actions.isNotEmpty()) {
                val report = container.taskEngine.executePlan(
                    command = command,
                    plannedActions = routed.actions,
                    brainSource = "${routed.route.label} (Always-On)",
                    language = prefs.language
                )
                "${routed.replyText} ${report.summary}"
            } else {
                routed.replyText
            }

            speakAndResume(responseText)
        }
    }

    private fun speakAndResume(reply: String) {
        _state.value = _state.value.copy(
            isProcessing = false,
            lastResponseText = reply
        )
        container.ttsEngine.speak(
            text = reply,
            voiceName = currentPrefs.voiceName,
            localeTag = currentPrefs.voiceLocale,
            speed = currentPrefs.voiceSpeed,
            pitch = currentPrefs.voicePitch
        )
        scheduleRestart(2800L)
    }

    private fun isSensitiveLockScreenRequest(command: String): Boolean {
        val lower = command.lowercase()
        val sensitive = listOf(
            "memory", "yaad hai", "password", "otp", "message", "whatsapp",
            "gmail", "email", "bank", "payment", "profile", "chat history", "backup"
        )
        return sensitive.any { it in lower }
    }

    private fun matchesWakePhrase(text: String, configured: String): Boolean {
        val lower = text.lowercase()
        val norm = configured.lowercase().trim()
        return lower.contains(norm) ||
            lower.contains("hey maya") ||
            lower.contains("he maya") ||
            lower.contains("hay maya") ||
            lower.contains("हे माया") ||
            lower.contains("ओ माया")
    }

    private fun stripWakePhrase(text: String, configured: String): String {
        return text
            .replace(Regex("(?i)(?:${Regex.escape(configured)}|hey maya|he maya|hay maya|हे माया|ओ माया)[,!.\\s]*"), "")
            .trim()
    }

    private fun acquireShortWakeLock() {
        runCatching {
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            val wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "maya:wake_command")
            wl.acquire(6000L)
        }
    }

    private fun scheduleRestart(delayMs: Long) {
        mainHandler.removeCallbacks(restartRunnable)
        if (!isStoppedByUser) {
            mainHandler.postDelayed(restartRunnable, delayMs)
        }
    }

    private fun destroyRecognizer() {
        runCatching {
            recognizer?.cancel()
            recognizer?.destroy()
        }
        recognizer = null
    }

    private fun stopGracefully() {
        isStoppedByUser = true
        mainHandler.removeCallbacks(restartRunnable)
        destroyRecognizer()
        _state.value = _state.value.copy(
            status = AlwaysOnStatus.INACTIVE,
            isListeningForWake = false,
            isListeningForCommand = false,
            isProcessing = false
        )
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        stopSelf()
    }

    override fun onDestroy() {
        isStoppedByUser = true
        mainHandler.removeCallbacks(restartRunnable)
        destroyRecognizer()
        container.ttsEngine.shutdown()
        serviceScope.cancel()
        if (_state.value.status == AlwaysOnStatus.ACTIVE) {
            _state.value = _state.value.copy(
                status = AlwaysOnStatus.SERVICE_INTERRUPTED,
                isListeningForWake = false,
                isListeningForCommand = false
            )
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Maya Always-On Voice",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Persistent indicator while Maya listens for 'Hey Maya'. Tap Stop Listening anytime."
                setShowBadge(false)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(statusText: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val openPending = PendingIntent.getActivity(
            this, 0, openIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = Intent(this, MayaAlwaysOnVoiceService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this, 1, stopIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("MAYA AI • Mic Active")
            .setContentText(statusText)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openPending)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop Listening", stopPending)
            .build()
    }

    private fun updateNotification(statusText: String) {
        val nm = getSystemService(NotificationManager::class.java)
        nm?.notify(NOTIFICATION_ID, buildNotification(statusText))
    }

    companion object {
        private const val TAG = "MayaAlwaysOnSvc"
        private const val CHANNEL_ID = "maya_always_on_voice_channel"
        private const val NOTIFICATION_ID = 4401

        const val ACTION_START = "com.babudivana.maya.ACTION_ALWAYS_ON_START"
        const val ACTION_STOP = "com.babudivana.maya.ACTION_ALWAYS_ON_STOP"
        const val ACTION_SIMULATE_WAKE = "com.babudivana.maya.ACTION_ALWAYS_ON_SIMULATE_WAKE"

        private val _state = MutableStateFlow(AlwaysOnServiceState())
        val state: StateFlow<AlwaysOnServiceState> = _state.asStateFlow()

        fun start(context: Context) {
            val intent = Intent(context, MayaAlwaysOnVoiceService::class.java).apply {
                action = ACTION_START
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, MayaAlwaysOnVoiceService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
