package com.babudivana.maya.verification

enum class TaskStatus(val code: String, val labelEn: String, val labelHi: String) {
    COMPLETED("COMPLETED", "Verified Complete", "काम सफलतापूर्वक पूरा हुआ"),
    PARTIAL("PARTIAL", "Partially Completed", "आंशिक रूप से पूरा हुआ"),
    FAILED("FAILED", "Failed", "यह काम पूरा नहीं हो पाया"),
    WAITING_PERMISSION("WAITING_PERMISSION", "Waiting for Permission", "आवश्यक अनुमति की प्रतीक्षा"),
    WAITING_CONFIRMATION("WAITING_CONFIRMATION", "Waiting for Confirmation", "आपकी पुष्टि की प्रतीक्षा"),
    INTERRUPTED("INTERRUPTED", "Interrupted", "काम बीच में रुक गया")
}

data class PlannedAction(
    val type: String, // open_app, scroll, swipe, home, back, recents, notifications, screenshot, click_text, type_text, save_memory, open_url
    val target: String = "",
    val description: String = ""
)

data class ExecutedAction(
    val action: PlannedAction,
    val attempted: Boolean,
    val verified: Boolean,
    val needsPermission: Boolean = false,
    val blockedForSafety: Boolean = false,
    val detail: String
)

data class TaskVerificationReport(
    val taskId: String,
    val command: String,
    val status: TaskStatus,
    val plannedActions: List<PlannedAction>,
    val executedActions: List<ExecutedAction>,
    val errors: List<String>,
    val summary: String,
    val executionTimeMs: Long,
    val brainSource: String,
    val timestamp: Long = System.currentTimeMillis()
)
