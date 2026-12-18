package com.babudivana.maya.voice.recognition

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class VoiceListenState(
    val isListening: Boolean = false,
    val partialText: String = "",
    val finalText: String = "",
    val rmsDb: Float = 0f,
    val errorMessage: String? = null,
    val isAvailable: Boolean = true
)

class VoiceRecognitionManager(private val context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var onFinalCallback: ((String) -> Unit)? = null

    private val _state = MutableStateFlow(
        VoiceListenState(isAvailable = SpeechRecognizer.isRecognitionAvailable(context))
    )
    val state: StateFlow<VoiceListenState> = _state.asStateFlow()

    fun startListening(localeTag: String = "hi-IN", onFinalResult: (String) -> Unit) {
        mainHandler.post {
            onFinalCallback = onFinalResult
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                _state.value = _state.value.copy(
                    isListening = false,
                    isAvailable = false,
                    errorMessage = "Speech recognition service is unavailable on this device."
                )
                return@post
            }

            runCatching {
                destroyInternal()
                val sr = SpeechRecognizer.createSpeechRecognizer(context)
                sr.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        _state.value = _state.value.copy(
                            isListening = true,
                            partialText = "",
                            finalText = "",
                            errorMessage = null
                        )
                    }

                    override fun onBeginningOfSpeech() {}

                    override fun onRmsChanged(rmsdB: Float) {
                        val normalized = ((rmsdB + 2f) / 12f).coerceIn(0.05f, 1f)
                        _state.value = _state.value.copy(rmsDb = normalized)
                    }

                    override fun onBufferReceived(buffer: ByteArray?) {}

                    override fun onEndOfSpeech() {
                        _state.value = _state.value.copy(rmsDb = 0f)
                    }

                    override fun onError(error: Int) {
                        val msg = when (error) {
                            SpeechRecognizer.ERROR_AUDIO -> "Audio recording error."
                            SpeechRecognizer.ERROR_CLIENT -> "Speech client interrupted."
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required."
                            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                                "Network error during speech recognition."
                            SpeechRecognizer.ERROR_NO_MATCH -> "Kuch sunai nahi diya — dubara boliye."
                            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Recognizer busy, try again."
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected."
                            else -> "Voice recognition error ($error)."
                        }
                        _state.value = _state.value.copy(
                            isListening = false,
                            rmsDb = 0f,
                            errorMessage = msg
                        )
                    }

                    override fun onResults(results: Bundle?) {
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val text = matches?.firstOrNull().orEmpty().trim()
                        _state.value = _state.value.copy(
                            isListening = false,
                            rmsDb = 0f,
                            partialText = "",
                            finalText = text,
                            errorMessage = if (text.isBlank()) "Could not hear clearly. Please try again." else null
                        )
                        if (text.isNotBlank()) {
                            onFinalCallback?.invoke(text)
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val partial = partialResults
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            .orEmpty()
                        if (partial.isNotBlank()) {
                            _state.value = _state.value.copy(partialText = partial)
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
                recognizer = sr

                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                }
                sr.startListening(intent)
            }.onFailure { e ->
                _state.value = _state.value.copy(
                    isListening = false,
                    errorMessage = "Could not start voice listener: ${e.localizedMessage}"
                )
            }
        }
    }

    fun stopListening() {
        mainHandler.post {
            runCatching { recognizer?.stopListening() }
            _state.value = _state.value.copy(isListening = false, rmsDb = 0f)
        }
    }

    fun clearError() {
        _state.value = _state.value.copy(errorMessage = null)
    }

    fun destroy() {
        mainHandler.post { destroyInternal() }
    }

    private fun destroyInternal() {
        runCatching {
            recognizer?.cancel()
            recognizer?.destroy()
        }
        recognizer = null
    }
}
