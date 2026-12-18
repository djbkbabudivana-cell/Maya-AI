package com.babudivana.maya.tasks

import com.babudivana.maya.database.MemoryRepository
import com.babudivana.maya.database.TaskRecordEntity
import com.babudivana.maya.database.TaskRepository
import com.babudivana.maya.device.actions.DeviceActionResult
import com.babudivana.maya.device.actions.DeviceController
import com.babudivana.maya.settings.AppLanguage
import com.babudivana.maya.verification.ExecutedAction
import com.babudivana.maya.verification.PlannedAction
import com.babudivana.maya.verification.TaskStatus
import com.babudivana.maya.verification.TaskVerificationReport
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class TaskExecutionEngine(
    private val deviceController: DeviceController,
    private val taskRepository: TaskRepository,
    private val memoryRepository: MemoryRepository
) {

    suspend fun executePlan(
        command: String,
        plannedActions: List<PlannedAction>,
        brainSource: String,
        language: AppLanguage,
        requireConfirmation: Boolean = false
    ): TaskVerificationReport {
        val startMs = System.currentTimeMillis()
        val taskId = "MAYA-" + UUID.randomUUID().toString().take(8).uppercase()

        if (requireConfirmation && plannedActions.isNotEmpty()) {
            val report = TaskVerificationReport(
                taskId = taskId,
                command = command,
                status = TaskStatus.WAITING_CONFIRMATION,
                plannedActions = plannedActions,
                executedActions = emptyList(),
                errors = emptyList(),
                summary = if (language == AppLanguage.HINDI) {
                    "इस कार्य को चलाने से पहले आपकी पुष्टि आवश्यक है।"
                } else {
                    "Waiting for your confirmation before executing device actions."
                },
                executionTimeMs = System.currentTimeMillis() - startMs,
                brainSource = brainSource
            )
            persistReport(report)
            return report
        }

        val executedList = mutableListOf<ExecutedAction>()
        val errors = mutableListOf<String>()
        var waitingPermission = false
        var blockedCount = 0

        for ((index, action) in plannedActions.withIndex()) {
            val result: DeviceActionResult = when (action.type.lowercase()) {
                "open_app" -> deviceController.openApp(action.target)
                "open_url" -> deviceController.openUrl(action.target)
                "scroll" -> deviceController.scroll(action.target.ifBlank { "down" })
                "swipe" -> deviceController.swipe(action.target.ifBlank { "left" })
                "home" -> deviceController.goHome()
                "back" -> deviceController.goBack()
                "recents" -> deviceController.openRecents()
                "notifications" -> deviceController.openNotifications()
                "quick_settings" -> deviceController.openQuickSettings()
                "screenshot" -> deviceController.takeScreenshot()
                "click_text" -> deviceController.clickText(action.target)
                "type_text" -> deviceController.typeText(action.target)
                "lock_screen" -> deviceController.lockScreen()
                "flashlight" -> deviceController.setFlashlight(action.target.lowercase() != "off")
                "set_alarm" -> {
                    val parts = action.target.split(":")
                    val h = parts.getOrNull(0)?.toIntOrNull() ?: 7
                    val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
                    deviceController.setAlarm(h, m)
                }
                "set_timer" -> deviceController.setTimer(action.target.toIntOrNull() ?: 60)
                "volume" -> deviceController.adjustVolume(action.target.ifBlank { "up" })
                "web_search" -> deviceController.searchWebInChrome(action.target)
                "open_maya" -> deviceController.returnToMaya()
                "open_display_settings" -> deviceController.openDisplaySettings()
                "open_sound_settings" -> deviceController.openSoundSettings()
                "save_memory" -> {
                    memoryRepository.saveMemory(
                        title = action.description.ifBlank { "Saved Note" },
                        content = action.target
                    )
                    DeviceActionResult("save_memory", true, true, detail = "Memory saved to Room database.")
                }
                else -> DeviceActionResult(action.type, false, false, detail = "Unsupported action type: ${action.type}")
            }

            executedList.add(
                ExecutedAction(
                    action = action,
                    attempted = result.attempted,
                    verified = result.verified,
                    needsPermission = result.needsPermission,
                    blockedForSafety = result.blockedForSafety,
                    detail = result.detail
                )
            )
            if (result.needsPermission) waitingPermission = true
            if (result.blockedForSafety) blockedCount++
            if (!result.verified) errors.add(result.detail)

            if (index < plannedActions.lastIndex) {
                delay(450L)
            }
        }

        val verifiedCount = executedList.count { it.verified }
        val total = executedList.size
        val status = when {
            total == 0 -> TaskStatus.COMPLETED
            verifiedCount == total -> TaskStatus.COMPLETED
            waitingPermission && verifiedCount == 0 -> TaskStatus.WAITING_PERMISSION
            verifiedCount > 0 -> TaskStatus.PARTIAL
            else -> TaskStatus.FAILED
        }

        val summary = buildSummary(status, verifiedCount, total, errors, language, blockedCount > 0)
        val elapsed = System.currentTimeMillis() - startMs

        val report = TaskVerificationReport(
            taskId = taskId,
            command = command,
            status = status,
            plannedActions = plannedActions,
            executedActions = executedList,
            errors = errors,
            summary = summary,
            executionTimeMs = elapsed,
            brainSource = brainSource
        )
        persistReport(report)
        return report
    }

    private fun buildSummary(
        status: TaskStatus,
        verified: Int,
        total: Int,
        errors: List<String>,
        language: AppLanguage,
        hadSafetyBlock: Boolean
    ): String {
        val firstReason = errors.firstOrNull().orEmpty()
        return when (language) {
            AppLanguage.HINDI -> when (status) {
                TaskStatus.COMPLETED -> "काम सफलतापूर्वक पूरा हुआ। ($verified/$total सत्यापित)"
                TaskStatus.PARTIAL -> "काम आंशिक रूप से पूरा हुआ ($verified/$total सत्यापित)। कारण: $firstReason"
                TaskStatus.WAITING_PERMISSION -> "यह काम पूरा नहीं हो पाया। कारण: आवश्यक अनुमति उपलब्ध नहीं है। $firstReason"
                TaskStatus.FAILED -> if (hadSafetyBlock) {
                    "सुरक्षा कारणों से यह एक्शन रोक दिया गया। $firstReason"
                } else {
                    "यह काम पूरा नहीं हो पाया। कारण: $firstReason"
                }
                TaskStatus.WAITING_CONFIRMATION -> "आपकी पुष्टि की प्रतीक्षा है।"
                TaskStatus.INTERRUPTED -> "यह काम बीच में रुक गया।"
            }
            AppLanguage.ENGLISH, AppLanguage.HINGLISH -> when (status) {
                TaskStatus.COMPLETED -> "Verified complete ($verified/$total actions confirmed)."
                TaskStatus.PARTIAL -> "Partially completed ($verified/$total verified). Reason: $firstReason"
                TaskStatus.WAITING_PERMISSION -> "Waiting for permission: $firstReason"
                TaskStatus.FAILED -> if (hadSafetyBlock) {
                    "Blocked for safety: $firstReason"
                } else {
                    "Task failed ($verified/$total verified). Reason: $firstReason"
                }
                TaskStatus.WAITING_CONFIRMATION -> "Waiting for user confirmation."
                TaskStatus.INTERRUPTED -> "Task was interrupted."
            }
        }
    }

    private suspend fun persistReport(report: TaskVerificationReport) {
        val plannedJson = JSONArray().apply {
            report.plannedActions.forEach {
                put(JSONObject().apply {
                    put("type", it.type)
                    put("target", it.target)
                    put("description", it.description)
                })
            }
        }.toString()

        val executedJson = JSONArray().apply {
            report.executedActions.forEach {
                put(JSONObject().apply {
                    put("type", it.action.type)
                    put("target", it.action.target)
                    put("attempted", it.attempted)
                    put("verified", it.verified)
                })
            }
        }.toString()

        val resultsJson = JSONArray().apply {
            report.executedActions.forEach {
                put(JSONObject().apply {
                    put("description", it.action.description)
                    put("verified", it.verified)
                    put("needsPermission", it.needsPermission)
                    put("blockedForSafety", it.blockedForSafety)
                    put("detail", it.detail)
                })
            }
        }.toString()

        taskRepository.recordTask(
            TaskRecordEntity(
                id = report.taskId,
                command = report.command,
                status = report.status.code,
                plannedActionsJson = plannedJson,
                executedActionsJson = executedJson,
                actionResultsJson = resultsJson,
                errors = report.errors.joinToString(" | "),
                summary = report.summary,
                executionTimeMs = report.executionTimeMs,
                brainSource = report.brainSource,
                timestamp = report.timestamp
            )
        )
    }
}
