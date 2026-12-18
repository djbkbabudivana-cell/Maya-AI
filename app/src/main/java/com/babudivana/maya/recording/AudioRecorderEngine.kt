package com.babudivana.maya.recording

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class CompletedRecordingMeta(
    val title: String,
    val filePath: String,
    val durationMs: Long,
    val fileSizeBytes: Long
)

data class RecorderUiState(
    val isRecording: Boolean = false,
    val isPaused: Boolean = false,
    val elapsedMs: Long = 0L,
    val amplitudes: List<Float> = emptyList(),
    val playingPath: String? = null,
    val playbackProgressMs: Long = 0L,
    val playbackDurationMs: Long = 0L,
    val errorMessage: String? = null
)

class AudioRecorderEngine(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private var recorder: MediaRecorder? = null
    private var player: MediaPlayer? = null
    private var activeFile: File? = null
    private var recordTitle: String = ""
    private var tickerJob: Job? = null
    private var playbackJob: Job? = null
    private var accumulatedMs: Long = 0L
    private var segmentStartMs: Long = 0L

    private val _state = MutableStateFlow(RecorderUiState())
    val state: StateFlow<RecorderUiState> = _state.asStateFlow()

    private fun recordingsDir(): File {
        val dir = File(context.filesDir, "maya_recordings")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun startRecording(customTitle: String = ""): Boolean {
        stopPlayback()
        return runCatching {
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            recordTitle = customTitle.trim().ifBlank { "Maya Note $timestamp" }
            val outFile = File(recordingsDir(), "maya_$timestamp.m4a")
            activeFile = outFile

            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setAudioEncodingBitRate(96000)
            mr.setAudioSamplingRate(44100)
            mr.setOutputFile(outFile.absolutePath)
            mr.prepare()
            mr.start()
            recorder = mr

            accumulatedMs = 0L
            segmentStartMs = System.currentTimeMillis()
            _state.value = RecorderUiState(isRecording = true, isPaused = false, elapsedMs = 0L, amplitudes = emptyList())
            startTicker()
            true
        }.getOrElse { e ->
            _state.value = _state.value.copy(
                isRecording = false,
                errorMessage = "Could not start recording: ${e.localizedMessage}"
            )
            releaseRecorder()
            false
        }
    }

    fun pauseRecording() {
        val mr = recorder ?: return
        if (!_state.value.isRecording || _state.value.isPaused) return
        runCatching {
            mr.pause()
            accumulatedMs += (System.currentTimeMillis() - segmentStartMs)
            tickerJob?.cancel()
            _state.value = _state.value.copy(isPaused = true, elapsedMs = accumulatedMs)
        }
    }

    fun resumeRecording() {
        val mr = recorder ?: return
        if (!_state.value.isRecording || !_state.value.isPaused) return
        runCatching {
            mr.resume()
            segmentStartMs = System.currentTimeMillis()
            _state.value = _state.value.copy(isPaused = false)
            startTicker()
        }
    }

    fun stopRecording(): CompletedRecordingMeta? {
        if (!_state.value.isRecording) return null
        tickerJob?.cancel()
        val finalDuration = if (_state.value.isPaused) {
            accumulatedMs
        } else {
            accumulatedMs + (System.currentTimeMillis() - segmentStartMs)
        }
        val file = activeFile
        runCatching { recorder?.stop() }
        releaseRecorder()
        _state.value = _state.value.copy(isRecording = false, isPaused = false, elapsedMs = 0L, amplitudes = emptyList())

        return if (file != null && file.exists() && file.length() > 0L) {
            CompletedRecordingMeta(
                title = recordTitle,
                filePath = file.absolutePath,
                durationMs = finalDuration.coerceAtLeast(500L),
                fileSizeBytes = file.length()
            )
        } else {
            null
        }
    }

    fun togglePlayback(filePath: String) {
        if (_state.value.isRecording) return
        if (_state.value.playingPath == filePath) {
            stopPlayback()
            return
        }
        stopPlayback()
        val file = File(filePath)
        if (!file.exists()) {
            _state.value = _state.value.copy(errorMessage = "Audio file not found.")
            return
        }
        runCatching {
            val mp = MediaPlayer().apply {
                setDataSource(filePath)
                prepare()
                setOnCompletionListener {
                    stopPlayback()
                }
                start()
            }
            player = mp
            _state.value = _state.value.copy(
                playingPath = filePath,
                playbackDurationMs = mp.duration.toLong(),
                playbackProgressMs = 0L,
                errorMessage = null
            )
            playbackJob = scope.launch(Dispatchers.Main) {
                while (isActive && player?.isPlaying == true) {
                    _state.value = _state.value.copy(
                        playbackProgressMs = player?.currentPosition?.toLong() ?: 0L
                    )
                    delay(120L)
                }
            }
        }.onFailure {
            _state.value = _state.value.copy(errorMessage = "Playback failed: ${it.localizedMessage}")
            stopPlayback()
        }
    }

    fun stopPlayback() {
        playbackJob?.cancel()
        runCatching {
            player?.stop()
            player?.release()
        }
        player = null
        _state.value = _state.value.copy(playingPath = null, playbackProgressMs = 0L, playbackDurationMs = 0L)
    }

    fun clearError() {
        _state.value = _state.value.copy(errorMessage = null)
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch(Dispatchers.Main) {
            while (isActive && _state.value.isRecording && !_state.value.isPaused) {
                val ampRaw = runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0)
                val normalized = (ampRaw / 24000f).coerceIn(0.06f, 1.0f)
                val updatedAmps = (_state.value.amplitudes + normalized).takeLast(36)
                val elapsed = accumulatedMs + (System.currentTimeMillis() - segmentStartMs)
                _state.value = _state.value.copy(elapsedMs = elapsed, amplitudes = updatedAmps)
                delay(90L)
            }
        }
    }

    private fun releaseRecorder() {
        runCatching { recorder?.release() }
        recorder = null
    }

    fun release() {
        tickerJob?.cancel()
        stopPlayback()
        releaseRecorder()
    }
}
