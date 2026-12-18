package com.babudivana.maya.ai.planner

import android.content.Context
import android.util.Log
import com.babudivana.maya.ai.offline.OfflineBrain
import com.babudivana.maya.ai.online.OnlineGeminiBrain
import com.babudivana.maya.core.DeviceInfoHelper
import com.babudivana.maya.database.ChatMessageEntity
import com.babudivana.maya.database.MemoryEntity
import com.babudivana.maya.settings.BrainMode
import com.babudivana.maya.settings.MayaPreferences
import com.babudivana.maya.verification.PlannedAction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException

enum class RouteDecision(val label: String) {
    NATIVE_DEVICE("Native Device"),
    OFFLINE_LOCAL("Offline Brain"),
    ONLINE_GEMINI("Online Gemini"),
    LOCAL_THEN_ONLINE("Hybrid (Local → Gemini)")
}

data class RoutedBrainResult(
    val replyText: String,
    val route: RouteDecision,
    val actions: List<PlannedAction> = emptyList(),
    val saveMemoryCandidate: Pair<String, String>? = null,
    val isError: Boolean = false
)

class HybridBrainRouter(
    private val context: Context,
    private val offlineBrain: OfflineBrain,
    private val onlineBrain: OnlineGeminiBrain
) {
    suspend fun process(
        command: String,
        history: List<ChatMessageEntity>,
        memories: List<MemoryEntity>,
        prefs: MayaPreferences,
        userName: String = "",
        onStreamingChunk: ((String) -> Unit)? = null
    ): RoutedBrainResult {
        val (isOnline, _) = DeviceInfoHelper.getNetworkStatus(context)
        val offlineResult = offlineBrain.analyze(command, prefs.language, memories, userName)

        // Direct device action or local memory save always routes locally first for speed & reliability
        if (offlineResult.actions.isNotEmpty() || offlineResult.saveMemoryCandidate != null) {
            return RoutedBrainResult(
                replyText = offlineResult.replyText,
                route = if (offlineResult.actions.isNotEmpty()) RouteDecision.NATIVE_DEVICE else RouteDecision.OFFLINE_LOCAL,
                actions = offlineResult.actions,
                saveMemoryCandidate = offlineResult.saveMemoryCandidate
            )
        }

        // Offline mode requested OR no network connectivity
        if (prefs.brainMode == BrainMode.OFFLINE || (!isOnline && prefs.brainMode == BrainMode.HYBRID)) {
            return RoutedBrainResult(
                replyText = offlineResult.replyText,
                route = RouteDecision.OFFLINE_LOCAL
            )
        }

        // In Hybrid mode, simple high-confidence greetings/time/hardware queries stay fast & local
        if (prefs.brainMode == BrainMode.HYBRID && !offlineResult.shouldEscalateToOnline && offlineResult.confidence >= 0.85f) {
            return RoutedBrainResult(
                replyText = offlineResult.replyText,
                route = RouteDecision.OFFLINE_LOCAL
            )
        }

        // Route to Firebase AI Logic (Gemini) for complex conversation, multi-step planning, or Online mode
        return try {
            val useStreaming = onStreamingChunk != null && !looksLikeMultiStepDeviceRequest(command)
            if (useStreaming) {
                val streamed = onlineBrain.streamChatReply(
                    userMessage = command,
                    historyEntities = history,
                    language = prefs.language,
                    memories = memories,
                    preferredModel = prefs.onlineModelName,
                    customNote = prefs.customPersonalityNote,
                    onChunk = { partial -> onStreamingChunk?.invoke(partial) }
                )
                if (streamed.isBlank()) {
                    RoutedBrainResult(
                        replyText = "Online AI returned an empty response.",
                        route = RouteDecision.ONLINE_GEMINI,
                        isError = true
                    )
                } else {
                    RoutedBrainResult(
                        replyText = streamed,
                        route = if (prefs.brainMode == BrainMode.HYBRID) RouteDecision.LOCAL_THEN_ONLINE else RouteDecision.ONLINE_GEMINI
                    )
                }
            } else {
                val planned = onlineBrain.generateStructuredPlan(
                    command = command,
                    language = prefs.language,
                    memories = memories,
                    customNote = prefs.customPersonalityNote
                )
                RoutedBrainResult(
                    replyText = planned.reply,
                    route = if (prefs.brainMode == BrainMode.HYBRID) RouteDecision.LOCAL_THEN_ONLINE else RouteDecision.ONLINE_GEMINI,
                    actions = planned.actions,
                    saveMemoryCandidate = planned.memoryToSave
                )
            }
        } catch (e: TimeoutCancellationException) {
            Log.e("HybridBrainRouter", "Online AI request timed out", e)
            RoutedBrainResult(
                replyText = "Online AI timed out. Please try again or switch to Offline Mode.",
                route = RouteDecision.ONLINE_GEMINI,
                isError = true
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("HybridBrainRouter", "Online AI failed", e)
            RoutedBrainResult(
                replyText = "Online AI error: ${e.localizedMessage ?: "Connection failed."}",
                route = RouteDecision.ONLINE_GEMINI,
                isError = true
            )
        }
    }

    private fun looksLikeMultiStepDeviceRequest(command: String): Boolean {
        val lower = command.lowercase()
        val keywords = listOf("open", "kholo", "scroll", "swipe", "tap", "click", "type", "screenshot", "home", "back", "recent", "remember", "yaad rakho")
        return keywords.any { it in lower }
    }
}
