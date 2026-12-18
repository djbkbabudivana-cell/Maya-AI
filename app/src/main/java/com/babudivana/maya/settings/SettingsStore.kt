package com.babudivana.maya.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.mayaDataStore: DataStore<Preferences> by preferencesDataStore(name = "maya_settings")

class SettingsStore(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val BRAIN_MODE = stringPreferencesKey("brain_mode")
        val THEME_VARIANT = stringPreferencesKey("theme_variant")
        val VOICE_NAME = stringPreferencesKey("voice_name")
        val VOICE_LOCALE = stringPreferencesKey("voice_locale")
        val VOICE_SPEED = floatPreferencesKey("voice_speed")
        val VOICE_PITCH = floatPreferencesKey("voice_pitch")
        val TTS_ENGINE = stringPreferencesKey("tts_engine")
        val AUTO_SPEAK = booleanPreferencesKey("auto_speak_replies")
        val NOTIFICATIONS = booleanPreferencesKey("notifications_enabled")
        val HAPTICS = booleanPreferencesKey("haptics_enabled")
        val WAKE_GREETING = booleanPreferencesKey("wake_greeting_enabled")
        val CONFIRM_ACTIONS = booleanPreferencesKey("confirm_device_actions")
        val ONLINE_MODEL = stringPreferencesKey("online_model_name")
        val PERSONALITY_NOTE = stringPreferencesKey("custom_personality_note")
        val ALWAYS_ON_ENABLED = booleanPreferencesKey("always_on_enabled")
        val WAKE_PHRASE = stringPreferencesKey("wake_phrase")
        val LOCK_SCREEN_ASSIST = booleanPreferencesKey("lock_screen_assist_enabled")
    }

    val preferencesFlow: Flow<MayaPreferences> = context.mayaDataStore.data
        .catch { e ->
            if (e is IOException) emit(androidx.datastore.preferences.core.emptyPreferences())
            else throw e
        }
        .map { prefs ->
            MayaPreferences(
                language = AppLanguage.entries.firstOrNull { it.name == prefs[Keys.LANGUAGE] }
                    ?: AppLanguage.ENGLISH,
                brainMode = BrainMode.entries.firstOrNull { it.name == prefs[Keys.BRAIN_MODE] }
                    ?: BrainMode.HYBRID,
                themeVariant = ThemeVariant.entries.firstOrNull { it.name == prefs[Keys.THEME_VARIANT] }
                    ?: ThemeVariant.NEON_ROYAL,
                voiceName = prefs[Keys.VOICE_NAME].orEmpty(),
                voiceLocale = prefs[Keys.VOICE_LOCALE] ?: "en-IN",
                voiceSpeed = prefs[Keys.VOICE_SPEED] ?: 1.0f,
                voicePitch = prefs[Keys.VOICE_PITCH] ?: 1.05f,
                ttsEnginePackage = prefs[Keys.TTS_ENGINE].orEmpty(),
                autoSpeakReplies = prefs[Keys.AUTO_SPEAK] ?: true,
                notificationsEnabled = prefs[Keys.NOTIFICATIONS] ?: true,
                hapticsEnabled = prefs[Keys.HAPTICS] ?: true,
                wakeGreetingEnabled = prefs[Keys.WAKE_GREETING] ?: true,
                confirmDeviceActions = prefs[Keys.CONFIRM_ACTIONS] ?: false,
                onlineModelName = prefs[Keys.ONLINE_MODEL] ?: "gemini-4-hydrogen",
                customPersonalityNote = prefs[Keys.PERSONALITY_NOTE].orEmpty(),
                alwaysOnEnabled = prefs[Keys.ALWAYS_ON_ENABLED] ?: false,
                wakePhrase = prefs[Keys.WAKE_PHRASE] ?: "Hey Maya",
                lockScreenAssistEnabled = prefs[Keys.LOCK_SCREEN_ASSIST] ?: true
            )
        }

    suspend fun updateLanguage(language: AppLanguage) {
        context.mayaDataStore.edit {
            it[Keys.LANGUAGE] = language.name
            it[Keys.VOICE_LOCALE] = language.ttsLocale
        }
    }

    suspend fun updateBrainMode(mode: BrainMode) {
        context.mayaDataStore.edit { it[Keys.BRAIN_MODE] = mode.name }
    }

    suspend fun updateTheme(variant: ThemeVariant) {
        context.mayaDataStore.edit { it[Keys.THEME_VARIANT] = variant.name }
    }

    suspend fun updateVoiceSettings(
        voiceName: String,
        voiceLocale: String,
        speed: Float,
        pitch: Float,
        enginePackage: String
    ) {
        context.mayaDataStore.edit {
            it[Keys.VOICE_NAME] = voiceName
            it[Keys.VOICE_LOCALE] = voiceLocale
            it[Keys.VOICE_SPEED] = speed.coerceIn(0.5f, 2.0f)
            it[Keys.VOICE_PITCH] = pitch.coerceIn(0.5f, 2.0f)
            it[Keys.TTS_ENGINE] = enginePackage
        }
    }

    suspend fun resetVoiceSettings() {
        context.mayaDataStore.edit {
            it[Keys.VOICE_NAME] = ""
            it[Keys.VOICE_LOCALE] = "en-IN"
            it[Keys.VOICE_SPEED] = 1.0f
            it[Keys.VOICE_PITCH] = 1.05f
            it[Keys.TTS_ENGINE] = ""
        }
    }

    suspend fun updateAutoSpeak(enabled: Boolean) {
        context.mayaDataStore.edit { it[Keys.AUTO_SPEAK] = enabled }
    }

    suspend fun updateNotifications(enabled: Boolean) {
        context.mayaDataStore.edit { it[Keys.NOTIFICATIONS] = enabled }
    }

    suspend fun updateHaptics(enabled: Boolean) {
        context.mayaDataStore.edit { it[Keys.HAPTICS] = enabled }
    }

    suspend fun updateWakeGreeting(enabled: Boolean) {
        context.mayaDataStore.edit { it[Keys.WAKE_GREETING] = enabled }
    }

    suspend fun updateConfirmActions(enabled: Boolean) {
        context.mayaDataStore.edit { it[Keys.CONFIRM_ACTIONS] = enabled }
    }

    suspend fun updateOnlineModel(modelName: String) {
        context.mayaDataStore.edit { it[Keys.ONLINE_MODEL] = modelName }
    }

    suspend fun updatePersonalityNote(note: String) {
        context.mayaDataStore.edit { it[Keys.PERSONALITY_NOTE] = note }
    }

    suspend fun updateAlwaysOnEnabled(enabled: Boolean) {
        context.mayaDataStore.edit { it[Keys.ALWAYS_ON_ENABLED] = enabled }
    }

    suspend fun updateWakePhrase(phrase: String) {
        context.mayaDataStore.edit { it[Keys.WAKE_PHRASE] = phrase.trim().ifBlank { "Hey Maya" } }
    }

    suspend fun updateLockScreenAssist(enabled: Boolean) {
        context.mayaDataStore.edit { it[Keys.LOCK_SCREEN_ASSIST] = enabled }
    }

    suspend fun resetAllPreferences() {
        context.mayaDataStore.edit { it.clear() }
    }
}
