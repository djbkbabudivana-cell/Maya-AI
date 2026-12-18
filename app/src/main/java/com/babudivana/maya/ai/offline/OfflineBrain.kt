package com.babudivana.maya.ai.offline

import com.babudivana.maya.core.DeviceInfoHelper
import com.babudivana.maya.database.MemoryEntity
import com.babudivana.maya.settings.AppLanguage
import com.babudivana.maya.verification.PlannedAction
import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class OfflineAnalysis(
    val replyText: String,
    val actions: List<PlannedAction> = emptyList(),
    val saveMemoryCandidate: Pair<String, String>? = null,
    val shouldEscalateToOnline: Boolean = false,
    val confidence: Float = 1.0f
)

class OfflineBrain(private val context: Context) {

    fun analyze(
        input: String,
        language: AppLanguage,
        memories: List<MemoryEntity>,
        userName: String = ""
    ): OfflineAnalysis {
        val raw = input.trim()
        val lower = raw.lowercase()
        val actions = mutableListOf<PlannedAction>()
        val greetingName = userName.takeIf { it.isNotBlank() }?.let { " $it" } ?: ""

        // 1. Parse multi-step device actions (supports Hindi + Hinglish + English)
        val appTarget = extractAppTarget(raw, lower)
        if (appTarget != null) {
            actions.add(
                PlannedAction(
                    type = "open_app",
                    target = appTarget,
                    description = "Open $appTarget"
                )
            )
        }

        if (containsAny(lower, "scroll down", "neeche scroll", "niche scroll", "नीचे स्क्रॉल", "scroll neeche", "scroll niche")) {
            actions.add(PlannedAction(type = "scroll", target = "down", description = "Scroll down"))
        } else if (containsAny(lower, "scroll up", "upar scroll", "ऊपर स्क्रॉल", "scroll upar")) {
            actions.add(PlannedAction(type = "scroll", target = "up", description = "Scroll up"))
        }

        when {
            containsAny(lower, "swipe left", "left swipe", "बाएँ स्वाइप") ->
                actions.add(PlannedAction(type = "swipe", target = "left", description = "Swipe left"))
            containsAny(lower, "swipe right", "right swipe", "दाएँ स्वाइप") ->
                actions.add(PlannedAction(type = "swipe", target = "right", description = "Swipe right"))
        }

        if (containsAny(lower, "go home", "home screen", "होम जाओ", "home jao", "ghar chalo")) {
            actions.add(PlannedAction(type = "home", description = "Navigate Home"))
        }
        if (containsAny(lower, "go back", "peeche jao", "piche jao", "पीछे जाओ", "back jao")) {
            actions.add(PlannedAction(type = "back", description = "Navigate Back"))
        }
        if (containsAny(lower, "recent app", "recents", "रीसेंट ऐप")) {
            actions.add(PlannedAction(type = "recents", description = "Open Recent Apps"))
        }
        if (containsAny(lower, "screenshot", "स्क्रीनशॉट")) {
            actions.add(PlannedAction(type = "screenshot", description = "Take Screenshot"))
        }
        if (containsAny(lower, "notification", "नोटिफिकेशन")) {
            actions.add(PlannedAction(type = "notifications", description = "Open Notifications"))
        }

        if (containsAny(lower, "phone lock", "screen lock", "lock my phone", "lock phone", "फोन लॉक", "स्क्रीन लॉक", "lock karo", "lock kar do")) {
            actions.add(PlannedAction(type = "lock_screen", description = "Lock device screen"))
        }

        when {
            containsAny(lower, "flashlight off", "torch off", "light band", "टॉर्च बंद", "फ्लैशलाइट बंद") ->
                actions.add(PlannedAction(type = "flashlight", target = "off", description = "Turn flashlight OFF"))
            containsAny(lower, "flashlight on", "torch on", "flashlight", "torch", "टॉर्च", "फ्लैशलाइट") ->
                actions.add(PlannedAction(type = "flashlight", target = "on", description = "Turn flashlight ON"))
        }

        if (containsAny(lower, "alarm lagao", "set alarm", "alarm set", "अलार्म लगाओ")) {
            val hourMatch = Regex("(\\d{1,2})(?::(\\d{2}))?").find(lower)
            val hour = hourMatch?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 7
            val minute = hourMatch?.groupValues?.getOrNull(2)?.toIntOrNull() ?: 0
            actions.add(PlannedAction(type = "set_alarm", target = "$hour:$minute", description = "Set alarm for $hour:${minute.toString().padStart(2, '0')}"))
        }

        if (containsAny(lower, "timer lagao", "set timer", "timer set", "टाइमर लगाओ")) {
            val num = Regex("(\\d+)").find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 60
            val seconds = if (containsAny(lower, "minute", "min", "मिनट")) num * 60 else num
            actions.add(PlannedAction(type = "set_timer", target = seconds.toString(), description = "Set timer for ${seconds}s"))
        }

        when {
            containsAny(lower, "volume up", "volume badhao", "awaz badhao", "आवाज़ बढ़ाओ") ->
                actions.add(PlannedAction(type = "volume", target = "up", description = "Increase volume"))
            containsAny(lower, "volume down", "volume kam", "awaz kam", "आवाज़ कम") ->
                actions.add(PlannedAction(type = "volume", target = "down", description = "Decrease volume"))
            containsAny(lower, "unmute") ->
                actions.add(PlannedAction(type = "volume", target = "unmute", description = "Unmute volume"))
            containsAny(lower, "mute", "silent") ->
                actions.add(PlannedAction(type = "volume", target = "mute", description = "Mute media volume"))
            containsAny(lower, "full volume", "max volume") ->
                actions.add(PlannedAction(type = "volume", target = "max", description = "Set max volume"))
        }

        if (containsAny(lower, "google par search", "search on google", "chrome kholkar google par search")) {
            val query = raw
                .replace(Regex("(?i).*?(?:google par search(?: karke dikhao| karo)?|search on google(?: for)?)\\s*"), "")
                .trim()
                .ifBlank { "Made in India AI" }
            actions.add(PlannedAction(type = "web_search", target = query, description = "Search Google in Chrome for '$query'"))
        }

        if (containsAny(lower, "brightness", "display setting", "ब्राइटनेस")) {
            actions.add(PlannedAction(type = "open_display_settings", description = "Open Display / Brightness Settings"))
        }

        if (containsAny(lower, "return to maya", "maya par wapas", "open maya")) {
            actions.add(PlannedAction(type = "open_maya", description = "Return to Maya"))
        }

        extractTypeText(raw)?.let { textToType ->
            actions.add(PlannedAction(type = "type_text", target = textToType, description = "Type '$textToType'"))
        }

        extractClickTarget(raw)?.let { label ->
            actions.add(PlannedAction(type = "click_text", target = label, description = "Tap '$label'"))
        }

        if (actions.isNotEmpty()) {
            val planText = actions.joinToString(" → ") { it.description }
            val intro = when (language) {
                AppLanguage.HINDI -> "जी, मैं यह प्लान चला रही हूँ: $planText"
                AppLanguage.ENGLISH -> "Executing plan: $planText"
                AppLanguage.HINGLISH -> "Ji$greetingName, yeh plan execute kar rahi hoon: $planText"
            }
            return OfflineAnalysis(replyText = intro, actions = actions, confidence = 0.95f)
        }

        // 2. Save memory intent
        extractMemoryText(raw)?.let { memText ->
            val title = memText.take(36).replaceFirstChar { it.uppercase() }
            val reply = when (language) {
                AppLanguage.HINDI -> "मैंने इसे आपकी पर्सनल मेमोरी में सेव कर लिया है: \"$memText\""
                AppLanguage.ENGLISH -> "Saved to your personal memory: \"$memText\""
                AppLanguage.HINGLISH -> "Done$greetingName! Maine yeh aapki personal memory mein save kar liya hai: \"$memText\""
            }
            return OfflineAnalysis(
                replyText = reply,
                saveMemoryCandidate = title to memText,
                confidence = 0.92f
            )
        }

        // 3. Recall memory intent
        if (containsAny(lower, "kya yaad hai", "meri memory", "my memory", "what do you remember", "mera naam", "my name")) {
            val relevant = if (lower.contains("naam") || lower.contains("name")) {
                memories.filter {
                    it.title.contains("name", true) || it.content.contains("name", true) ||
                        it.content.contains("naam", true)
                }
            } else memories.take(5)

            if (relevant.isNotEmpty()) {
                val list = relevant.joinToString("\n") { "• ${it.title}: ${it.content}" }
                val reply = when (language) {
                    AppLanguage.HINDI -> "आपकी सेव की गई मेमोरी:\n$list"
                    AppLanguage.ENGLISH -> "Here is what I remember:\n$list"
                    AppLanguage.HINGLISH -> "Mujhe yeh sab yaad hai$greetingName:\n$list"
                }
                return OfflineAnalysis(replyText = reply, confidence = 0.9f)
            }
        }

        // 4. Time & Date
        if (containsAny(lower, "time", "samay", "kitne baje", "समय", "तारीख", "date", "aaj ka din")) {
            val now = Date()
            val timeStr = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(now)
            val dateStr = SimpleDateFormat("EEEE, dd MMMM yyyy", Locale.getDefault()).format(now)
            val reply = when (language) {
                AppLanguage.HINDI -> "अभी समय है $timeStr और आज $dateStr है।"
                AppLanguage.ENGLISH -> "It is currently $timeStr on $dateStr."
                AppLanguage.HINGLISH -> "Abhi $timeStr baj rahe hain, aur aaj $dateStr hai$greetingName."
            }
            return OfflineAnalysis(replyText = reply, confidence = 0.98f)
        }

        // 5. Device Hardware Info
        if (containsAny(lower, "ram", "storage", "device info", "phone info", "hardware")) {
            val info = DeviceInfoHelper.inspectDevice(context)
            val reply = buildString {
                append("${info.manufacturer} ${info.model} (Android ${info.androidVersion}, API ${info.apiLevel})\n")
                append("RAM: ${info.availableRamMb} MB free / ${info.totalRamMb} MB total\n")
                append("Storage: ${String.format(Locale.US, "%.1f", info.freeStorageGb)} GB free\n")
                append("Network: ${info.networkType}\n")
                append("Offline Tier: ${info.recommendedOfflineTier}")
            }
            return OfflineAnalysis(replyText = reply, confidence = 0.95f)
        }

        // 6. Greetings & Warm Personality
        if (containsAny(lower, "hello", "hi ", "hey", "namaste", "namaskar", "नमस्ते", "kaisi ho", "kaise ho", "good morning", "good evening", "good night")) {
            val reply = when {
                lower.contains("kaisi ho") || lower.contains("how are you") -> when (language) {
                    AppLanguage.HINDI -> "मैं बिल्कुल बढ़िया हूँ$greetingName! बताइए, आज क्या मदद करूँ?"
                    AppLanguage.ENGLISH -> "I am doing great$greetingName! How can I help you today?"
                    AppLanguage.HINGLISH -> "Main bilkul mast hoon$greetingName! Aap bataiye, aaj kya kaam karein?"
                }
                lower.contains("good night") -> when (language) {
                    AppLanguage.HINDI -> "शुभ रात्रि$greetingName! आराम से सो जाइए, कल मिलते हैं।"
                    AppLanguage.ENGLISH -> "Good night$greetingName! Rest well, talk to you tomorrow."
                    AppLanguage.HINGLISH -> "Shubh ratri$greetingName! Aaram se so jaiye, kal milte hain."
                }
                else -> when (language) {
                    AppLanguage.HINDI -> "नमस्ते$greetingName! मैं माया हूँ, आपकी पर्सनल AI असिस्टेंट। आज क्या करना है?"
                    AppLanguage.ENGLISH -> "Hello$greetingName! I am Maya, your personal AI assistant. What can I do for you?"
                    AppLanguage.HINGLISH -> "Namaste$greetingName! Main Maya hoon — aapki personal AI agent. Boliye, aaj kya help karoon?"
                }
            }
            return OfflineAnalysis(replyText = reply, confidence = 0.9f)
        }

        // 7. Light joke offline
        if (containsAny(lower, "joke", "chutkula", "funny", "जोक", "हंसाओ")) {
            val jokes = listOf(
                "Teacher: Beta phone silent par rakho. Student: Sir maine rakh diya... bas phone mere dost ke jokes par vibrate karta hai!",
                "Wi-Fi aur dosti mein ek common baat hai — dono tabhi slow ho jaate hain jab sabse zyada zaroorat hoti hai!",
                "Maya logic: Jab user bole 'bas 5 minute', AI bhi jaanta hai ki woh kam se kam aadha ghanta hai!"
            )
            return OfflineAnalysis(replyText = jokes.random(), confidence = 0.85f)
        }

        // 8. Complex / open-ended query → escalate to Online Gemini Brain
        val fallbackReply = when (language) {
            AppLanguage.HINDI -> "अभी मैं ऑफलाइन मोड में हूँ। मैं ऐप खोलने, स्क्रॉल करने, मेमोरी सेव करने और समय बताने जैसे काम तुरंत कर सकती हूँ। गहरे सवालों के लिए Hybrid या Online मोड चालू करें।"
            AppLanguage.ENGLISH -> "I'm currently in Offline Mode. I can open apps, scroll, save memories, inspect your device, and answer basic queries. Switch to Hybrid or Online mode for deep Gemini reasoning."
            AppLanguage.HINGLISH -> "Abhi main Offline Mode mein hoon$greetingName. Apps kholna, scroll, memory save, time aur device info main turant kar sakti hoon. Detailed jawab ke liye Hybrid ya Online mode use karein."
        }
        return OfflineAnalysis(
            replyText = fallbackReply,
            shouldEscalateToOnline = true,
            confidence = 0.35f
        )
    }

    private fun extractAppTarget(raw: String, lower: String): String? {
        val known = listOf(
            "youtube", "यूट्यूब", "whatsapp", "व्हाट्सएप", "chrome", "क्रोम",
            "instagram", "telegram", "maps", "spotify", "gmail", "play store",
            "calendar", "clock", "calculator", "camera", "कैमरा", "settings", "सेटिंग"
        )
        val hasOpenVerb = containsAny(lower, "open ", "kholo", "khol do", "chalu karo", "launch ", "खोलो", "खोल दो", "चालू करो", "start ")
        if (hasOpenVerb) {
            known.firstOrNull { lower.contains(it) }?.let { return it }
            // Generic regex: "open <app>" or "<app> kholo"
            val openRegex = Regex("open\\s+([a-zA-Z0-9\\s]{2,20})(?:\\s+and|\\s+aur|,|$)", RegexOption.IGNORE_CASE)
            openRegex.find(raw)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }?.let { return it }

            val kholoRegex = Regex("^([a-zA-Z0-9\\s]{2,20})\\s+(?:kholo|khol do|chalu karo)", RegexOption.IGNORE_CASE)
            kholoRegex.find(raw)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }?.let { return it }
        }
        return null
    }

    private fun extractTypeText(raw: String): String? {
        val regex = Regex("(?:type|likho|enter text)\\s+[\"']?([^\"']+)[\"']?$", RegexOption.IGNORE_CASE)
        return regex.find(raw)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }
    }

    private fun extractClickTarget(raw: String): String? {
        val regex = Regex("(?:tap|click)\\s+(?:on\\s+)?[\"']?([^\"']+)[\"']?$", RegexOption.IGNORE_CASE)
        return regex.find(raw)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }
    }

    private fun extractMemoryText(raw: String): String? {
        val patterns = listOf(
            Regex("(?:remember that|remember|yaad rakho ki|yaad rakho|याद रखो कि|याद रखो)\\s+(.+)", RegexOption.IGNORE_CASE),
            Regex("(?:save memory|memory save karo)\\s*[:\\-]?\\s*(.+)", RegexOption.IGNORE_CASE)
        )
        for (p in patterns) {
            p.find(raw)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }?.let { return it }
        }
        return null
    }

    private fun containsAny(text: String, vararg terms: String): Boolean =
        terms.any { text.contains(it) }
}
