package com.babudivana.maya.voice.tts

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

data class InstalledVoiceInfo(
    val name: String,
    val displayLabel: String,
    val localeTag: String,
    val isIndian: Boolean,
    val likelyFemale: Boolean,
    val requiresNetwork: Boolean
)

data class TtsEngineInfo(
    val packageName: String,
    val label: String
)

data class TtsState(
    val isReady: Boolean = false,
    val isSpeaking: Boolean = false,
    val activeEnginePackage: String = "",
    val availableEngines: List<TtsEngineInfo> = emptyList(),
    val availableVoices: List<InstalledVoiceInfo> = emptyList(),
    val statusMessage: String = "Initializing TTS engine..."
)

class MayaTtsEngine(private val context: Context) {

    private var tts: TextToSpeech? = null
    private val _state = MutableStateFlow(TtsState())
    val state: StateFlow<TtsState> = _state.asStateFlow()

    init {
        initialize(enginePackage = null)
    }

    fun initialize(enginePackage: String? = null) {
        shutdown()
        val initListener = TextToSpeech.OnInitListener { status ->
            if (status == TextToSpeech.SUCCESS) {
                val engine = tts ?: return@OnInitListener
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _state.value = _state.value.copy(isSpeaking = true)
                    }

                    override fun onDone(utteranceId: String?) {
                        _state.value = _state.value.copy(isSpeaking = false)
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _state.value = _state.value.copy(isSpeaking = false)
                    }
                })

                val engines = runCatching {
                    engine.engines.map { TtsEngineInfo(it.name, it.label) }
                }.getOrDefault(emptyList())

                val voices = runCatching {
                    engine.voices.orEmpty()
                        .filter { it.locale != null }
                        .map { v -> mapVoice(v) }
                        .sortedWith(
                            compareByDescending<InstalledVoiceInfo> { it.isIndian }
                                .thenByDescending { it.likelyFemale }
                                .thenBy { it.localeTag }
                        )
                }.getOrDefault(emptyList())

                _state.value = TtsState(
                    isReady = true,
                    isSpeaking = false,
                    activeEnginePackage = enginePackage ?: engine.defaultEngine.orEmpty(),
                    availableEngines = engines,
                    availableVoices = voices,
                    statusMessage = "Ready • ${voices.size} installed voices detected"
                )
            } else {
                _state.value = _state.value.copy(
                    isReady = false,
                    statusMessage = "TTS engine unavailable on this device."
                )
            }
        }

        tts = if (!enginePackage.isNullOrBlank()) {
            TextToSpeech(context.applicationContext, initListener, enginePackage)
        } else {
            TextToSpeech(context.applicationContext, initListener)
        }
    }

    private fun mapVoice(v: Voice): InstalledVoiceInfo {
        val tag = v.locale.toLanguageTag()
        val lowerName = v.name.lowercase()
        val isIndian = tag.startsWith("hi", true) ||
            tag.endsWith("-IN", true) ||
            v.locale.country.equals("IN", true)
        val likelyFemale = lowerName.contains("female") ||
            lowerName.contains("-f") ||
            lowerName.contains("hia") ||
            lowerName.contains("hid") ||
            lowerName.contains("ena") ||
            lowerName.contains("end") ||
            lowerName.contains("sfg") ||
            lowerName.contains("wavenet-a") ||
            lowerName.contains("wavenet-d")
        val langLabel = v.locale.getDisplayLanguage(Locale.ENGLISH)
        val countryLabel = v.locale.getDisplayCountry(Locale.ENGLISH).takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""
        val hint = if (likelyFemale) " • Female-style" else ""
        val net = if (v.isNetworkConnectionRequired) " • Cloud" else " • Local"
        return InstalledVoiceInfo(
            name = v.name,
            displayLabel = "$langLabel$countryLabel$hint$net",
            localeTag = tag,
            isIndian = isIndian,
            likelyFemale = likelyFemale,
            requiresNetwork = v.isNetworkConnectionRequired
        )
    }

    fun speak(
        text: String,
        voiceName: String = "",
        localeTag: String = "hi-IN",
        speed: Float = 1.0f,
        pitch: Float = 1.05f
    ) {
        val engine = tts ?: return
        if (!_state.value.isReady || text.isBlank()) return

        runCatching {
            val targetLocale = Locale.forLanguageTag(localeTag)
            val chosenVoice = if (voiceName.isNotBlank()) {
                engine.voices?.firstOrNull { it.name == voiceName }
            } else {
                engine.voices?.firstOrNull {
                    it.locale.toLanguageTag().equals(localeTag, true) && !it.isNetworkConnectionRequired
                } ?: engine.voices?.firstOrNull {
                    it.locale.language.equals(targetLocale.language, true)
                }
            }
            if (chosenVoice != null) {
                engine.voice = chosenVoice
            } else {
                engine.language = targetLocale
            }
            engine.setSpeechRate(speed.coerceIn(0.5f, 2.0f))
            engine.setPitch(pitch.coerceIn(0.5f, 2.0f))
            engine.speak(text.take(900), TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
        }
    }

    fun stop() {
        runCatching { tts?.stop() }
        _state.value = _state.value.copy(isSpeaking = false)
    }

    fun shutdown() {
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
    }
}
