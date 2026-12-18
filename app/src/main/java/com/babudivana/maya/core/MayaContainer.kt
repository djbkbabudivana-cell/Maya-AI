package com.babudivana.maya.core

import android.content.Context
import com.babudivana.maya.ai.offline.OfflineBrain
import com.babudivana.maya.ai.online.OnlineGeminiBrain
import com.babudivana.maya.ai.planner.HybridBrainRouter
import com.babudivana.maya.database.ChatRepository
import com.babudivana.maya.database.MayaDatabase
import com.babudivana.maya.database.MemoryRepository
import com.babudivana.maya.database.ProfileRepository
import com.babudivana.maya.database.RecordingRepository
import com.babudivana.maya.database.TaskRepository
import com.babudivana.maya.device.actions.DeviceController
import com.babudivana.maya.recording.AudioRecorderEngine
import com.babudivana.maya.settings.SettingsStore
import com.babudivana.maya.tasks.TaskExecutionEngine
import com.babudivana.maya.utils.BackupManager
import com.babudivana.maya.voice.recognition.VoiceRecognitionManager
import com.babudivana.maya.voice.tts.MayaTtsEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class MayaContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val appScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val database: MayaDatabase = MayaDatabase.getInstance(appContext)
    val settingsStore: SettingsStore = SettingsStore(appContext)

    val chatRepository: ChatRepository = ChatRepository(database.chatDao())
    val memoryRepository: MemoryRepository = MemoryRepository(database.memoryDao())
    val taskRepository: TaskRepository = TaskRepository(database.taskDao())
    val recordingRepository: RecordingRepository = RecordingRepository(database.recordingDao())
    val profileRepository: ProfileRepository = ProfileRepository(database.profileDao())

    val deviceController: DeviceController = DeviceController(appContext)
    val voiceRecognition: VoiceRecognitionManager = VoiceRecognitionManager(appContext)
    val ttsEngine: MayaTtsEngine = MayaTtsEngine(appContext)
    val audioRecorder: AudioRecorderEngine = AudioRecorderEngine(appContext, appScope)

    val offlineBrain: OfflineBrain = OfflineBrain(appContext)
    val onlineBrain: OnlineGeminiBrain = OnlineGeminiBrain()
    val brainRouter: HybridBrainRouter = HybridBrainRouter(appContext, offlineBrain, onlineBrain)

    val taskEngine: TaskExecutionEngine = TaskExecutionEngine(
        deviceController = deviceController,
        taskRepository = taskRepository,
        memoryRepository = memoryRepository
    )

    val backupManager: BackupManager = BackupManager(database)
    val authManager: com.babudivana.maya.auth.MayaAuthManager = com.babudivana.maya.auth.MayaAuthManager(appContext)
    val licenseRepository: com.babudivana.maya.licensing.LicenseFirestoreRepository =
        com.babudivana.maya.licensing.LicenseFirestoreRepository(appContext)
}
