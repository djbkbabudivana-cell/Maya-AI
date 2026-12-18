package com.babudivana.maya.settings

enum class AppLanguage(val code: String, val displayName: String, val ttsLocale: String, val sttLocale: String) {
    ENGLISH("en", "English", "en-IN", "en-IN"),
    HINDI("hi", "Hindi", "hi-IN", "hi-IN"),
    HINGLISH("hinglish", "Hinglish", "hi-IN", "hi-IN")
}

enum class BrainMode(val label: String, val description: String) {
    HYBRID("Hybrid", "Smart routing between offline brain, native actions & Gemini online"),
    OFFLINE("Offline Only", "100% local commands, device actions & personal memory"),
    ONLINE("Online Priority", "Uses Firebase AI Logic (Gemini) for rich reasoning & replies")
}

enum class ThemeVariant(val label: String) {
    NEON_ROYAL("Neon Royal"),
    MIDNIGHT_ROSE("Midnight Rose"),
    CYBER_VIOLET("Cyber Violet"),
    CLEAN_LIGHT("Clean Light")
}

data class MayaPreferences(
    val language: AppLanguage = AppLanguage.ENGLISH,
    val brainMode: BrainMode = BrainMode.HYBRID,
    val themeVariant: ThemeVariant = ThemeVariant.NEON_ROYAL,
    val voiceName: String = "",
    val voiceLocale: String = "en-IN",
    val voiceSpeed: Float = 1.0f,
    val voicePitch: Float = 1.05f,
    val ttsEnginePackage: String = "",
    val autoSpeakReplies: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val wakeGreetingEnabled: Boolean = true,
    val confirmDeviceActions: Boolean = false,
    val onlineModelName: String = "gemini-4-hydrogen",
    val customPersonalityNote: String = "",
    val alwaysOnEnabled: Boolean = false,
    val wakePhrase: String = "Hey Maya",
    val lockScreenAssistEnabled: Boolean = true
)
