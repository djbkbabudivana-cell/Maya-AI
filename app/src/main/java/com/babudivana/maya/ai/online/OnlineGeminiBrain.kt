package com.babudivana.maya.ai.online

import android.util.Log
import com.babudivana.maya.database.ChatMessageEntity
import com.babudivana.maya.database.MemoryEntity
import com.babudivana.maya.settings.AppLanguage
import com.babudivana.maya.verification.PlannedAction
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "MayaOnlineGemini"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

data class OnlinePlannedResponse(
    val reply: String,
    val actions: List<PlannedAction> = emptyList(),
    val memoryToSave: Pair<String, String>? = null
)

class OnlineGeminiBrain {

    private fun buildSystemPrompt(
        language: AppLanguage,
        memories: List<MemoryEntity>,
        customNote: String
    ): Content = content("system") {
        val langRule = when (language) {
            AppLanguage.HINDI -> "Reply primarily in natural, warm, respectful Hindi (Devanagari script)."
            AppLanguage.ENGLISH -> "Reply in warm, clear Indian English."
            AppLanguage.HINGLISH -> "Reply naturally in friendly Hinglish (Hindi-English mix, Roman script) matching the user's tone."
        }
        val memContext = if (memories.isEmpty()) {
            "No saved personal memories yet."
        } else {
            memories.take(12).joinToString("\n") { "- [${it.category}] ${it.title}: ${it.content}" }
        }
        text(
            """
            You are MAYA, a warm, respectful, helpful Indian female personal AI voice assistant and Android agent created by Babu Divana rtx.
            Personality: approachable, smart, calm, light humor when appropriate, concise for quick answers, detailed when asked. Never pretend to be a real human.
            Language rule: $langRule
            Safety & Honesty rule:
            - Never falsely claim you already opened an app, tapped a button, sent a message, or completed a device action. The app's Task Verification Engine executes and verifies real actions separately.
            - Never bypass Android security, OTP, authentication, or payments.
            User Personal Memories:
            $memContext
            ${if (customNote.isNotBlank()) "User preference note: $customNote" else ""}
            """.trimIndent()
        )
    }

    private fun createChatModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstruction: Content
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        systemInstruction = systemInstruction,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }
    )

    private val actionPlanSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "reply" to Schema.string(description = "Warm natural response for the user"),
                "actions" to Schema.array(
                    description = "Optional ordered Android device actions to execute (empty array if conversational only)",
                    items = Schema.obj(
                        properties = mapOf(
                            "type" to Schema.enumeration(
                                values = listOf(
                                    "open_app", "scroll", "swipe", "home", "back",
                                    "recents", "notifications", "screenshot", "click_text",
                                    "type_text", "open_url", "lock_screen", "flashlight",
                                    "set_alarm", "set_timer", "volume", "web_search",
                                    "open_maya", "open_display_settings"
                                ),
                                description = "Supported Android action type"
                            ),
                            "target" to Schema.string(description = "App name, direction (up/down/left/right), text, or URL"),
                            "description" to Schema.string(description = "Short human-readable step description")
                        )
                    )
                ),
                "saveMemoryTitle" to Schema.string(description = "Optional short title if user asked Maya to remember something", nullable = true),
                "saveMemoryContent" to Schema.string(description = "Optional content to persist in user memory", nullable = true)
            ),
            optionalProperties = listOf("saveMemoryTitle", "saveMemoryContent")
        )
    }

    private fun createPlannerModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstruction: Content
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        systemInstruction = systemInstruction,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = actionPlanSchema
            maxOutputTokens = 4096
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }
    )

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun streamChatReply(
        userMessage: String,
        historyEntities: List<ChatMessageEntity>,
        language: AppLanguage,
        memories: List<MemoryEntity>,
        preferredModel: String,
        customNote: String,
        onChunk: (String) -> Unit
    ): String {
        val sys = buildSystemPrompt(language, memories, customNote)
        val primaryName = if (preferredModel == "gemini-3.5-flash-lite") "gemini-3.5-flash-lite" else "gemini-4-hydrogen"
        val primaryLevel = if (primaryName == "gemini-3.5-flash-lite") ThinkingLevel.MINIMAL else ThinkingLevel.LOW
        val primary = createChatModel(primaryName, primaryLevel, sys)
        val fallback = createChatModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, sys)

        val history = historyEntities.takeLast(14)
            .filter { !it.isError && (it.role == "user" || it.role == "assistant") }
            .map { msg ->
                content(if (msg.role == "user") "user" else "model") {
                    text(msg.content)
                }
            }

        return runWithFallback(primary, fallback) { model ->
            val chat = model.startChat(history = history)
            val accumulated = StringBuilder()
            chat.sendMessageStream(userMessage).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onChunk(accumulated.toString())
                }
            }
            accumulated.toString()
        }
    }

    suspend fun generateStructuredPlan(
        command: String,
        language: AppLanguage,
        memories: List<MemoryEntity>,
        customNote: String
    ): OnlinePlannedResponse {
        val sys = buildSystemPrompt(language, memories, customNote)
        val primary = createPlannerModel("gemini-4-hydrogen", ThinkingLevel.LOW, sys)
        val fallback = createPlannerModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, sys)

        val jsonText = runWithFallback(primary, fallback) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(
                "Analyze this user request and return structured JSON with a friendly reply and optional safe Android actions: $command"
            ).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            return OnlinePlannedResponse(reply = "I received an empty response from the online model.")
        }

        val root = JSONObject(jsonText)
        val reply = root.optString("reply").ifBlank { "I understood your request." }
        val actionsArr = root.optJSONArray("actions")
        val actions = mutableListOf<PlannedAction>()
        if (actionsArr != null) {
            for (i in 0 until actionsArr.length()) {
                val obj = actionsArr.getJSONObject(i)
                val type = obj.optString("type").trim()
                if (type.isNotBlank()) {
                    actions.add(
                        PlannedAction(
                            type = type,
                            target = obj.optString("target"),
                            description = obj.optString("description").ifBlank { "$type ${obj.optString("target")}".trim() }
                        )
                    )
                }
            }
        }
        val memTitle = if (root.isNull("saveMemoryTitle")) null else root.optString("saveMemoryTitle").takeIf { it.isNotBlank() }
        val memContent = if (root.isNull("saveMemoryContent")) null else root.optString("saveMemoryContent").takeIf { it.isNotBlank() }
        val memPair = if (memTitle != null && memContent != null) memTitle to memContent else null

        return OnlinePlannedResponse(reply = reply, actions = actions, memoryToSave = memPair)
    }

    suspend fun testConnection(prompt: String): Pair<String, Long> {
        val start = System.currentTimeMillis()
        val sys = content("system") {
            text("You are Maya AI by Babu Divana rtx. Respond concisely in 1-2 sentences.")
        }
        val primary = createChatModel("gemini-4-hydrogen", ThinkingLevel.LOW, sys)
        val fallback = createChatModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, sys)
        val response = runWithFallback(primary, fallback) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString()
        }
        val elapsed = System.currentTimeMillis() - start
        return response to elapsed
    }
}
