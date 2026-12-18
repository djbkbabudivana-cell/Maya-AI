package com.babudivana.maya.device.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withTimeoutOrNull

data class AccessibilityActionOutcome(
    val executed: Boolean,
    val verified: Boolean,
    val detail: String,
    val blockedForSafety: Boolean = false
)

class MayaAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isConnected.value = true
        _activePackage.value = rootInActiveWindow?.packageName?.toString()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString()
        if (!pkg.isNullOrBlank()) {
            _activePackage.value = pkg
            if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                _lastWindowChangeMs.value = System.currentTimeMillis()
            }
        }
    }

    override fun onInterrupt() {
        // No continuous loops to interrupt
    }

    override fun onDestroy() {
        super.onDestroy()
        if (instance === this) {
            instance = null
        }
        _isConnected.value = false
    }

    private fun isSensitivePackage(pkg: String?): Boolean {
        if (pkg.isNullOrBlank()) return false
        val lower = pkg.lowercase()
        return SENSITIVE_KEYWORDS.any { it in lower }
    }

    fun performHome(): AccessibilityActionOutcome {
        val ok = performGlobalAction(GLOBAL_ACTION_HOME)
        return AccessibilityActionOutcome(
            executed = ok,
            verified = ok,
            detail = if (ok) "Home global action dispatched." else "System declined Home action."
        )
    }

    fun performBack(): AccessibilityActionOutcome {
        val ok = performGlobalAction(GLOBAL_ACTION_BACK)
        return AccessibilityActionOutcome(
            executed = ok,
            verified = ok,
            detail = if (ok) "Back global action dispatched." else "System declined Back action."
        )
    }

    fun performRecents(): AccessibilityActionOutcome {
        val ok = performGlobalAction(GLOBAL_ACTION_RECENTS)
        return AccessibilityActionOutcome(
            executed = ok,
            verified = ok,
            detail = if (ok) "Recent apps opened." else "System declined Recents action."
        )
    }

    fun performNotifications(): AccessibilityActionOutcome {
        val ok = performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
        return AccessibilityActionOutcome(
            executed = ok,
            verified = ok,
            detail = if (ok) "Notification shade expanded." else "Could not open notifications."
        )
    }

    fun performQuickSettings(): AccessibilityActionOutcome {
        val ok = performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)
        return AccessibilityActionOutcome(
            executed = ok,
            verified = ok,
            detail = if (ok) "Quick Settings opened." else "Could not open Quick Settings."
        )
    }

    fun performScreenshot(): AccessibilityActionOutcome {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val ok = performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
            AccessibilityActionOutcome(
                executed = ok,
                verified = ok,
                detail = if (ok) "Screenshot capture triggered." else "Device declined screenshot action."
            )
        } else {
            AccessibilityActionOutcome(
                executed = false,
                verified = false,
                detail = "Screenshot global action requires Android 9 (API 28) or higher."
            )
        }
    }

    suspend fun performScroll(direction: String): AccessibilityActionOutcome {
        val metrics = resources.displayMetrics
        val cx = metrics.widthPixels * 0.5f
        val startY: Float
        val endY: Float
        when (direction.lowercase()) {
            "up" -> {
                startY = metrics.heightPixels * 0.30f
                endY = metrics.heightPixels * 0.78f
            }
            else -> {
                startY = metrics.heightPixels * 0.78f
                endY = metrics.heightPixels * 0.30f
            }
        }
        return dispatchSwipeGesture(cx, startY, cx, endY, 380L, "Scroll ${direction.lowercase()}")
    }

    suspend fun performSwipe(direction: String): AccessibilityActionOutcome {
        val metrics = resources.displayMetrics
        val cy = metrics.heightPixels * 0.5f
        return when (direction.lowercase()) {
            "left" -> dispatchSwipeGesture(
                metrics.widthPixels * 0.82f, cy, metrics.widthPixels * 0.18f, cy, 320L, "Swipe left"
            )
            "right" -> dispatchSwipeGesture(
                metrics.widthPixels * 0.18f, cy, metrics.widthPixels * 0.82f, cy, 320L, "Swipe right"
            )
            "up" -> performScroll("down")
            else -> performScroll("up")
        }
    }

    suspend fun performTapAt(xRatio: Float, yRatio: Float): AccessibilityActionOutcome {
        val root = rootInActiveWindow
        if (isSensitivePackage(root?.packageName?.toString())) {
            return AccessibilityActionOutcome(
                executed = false,
                verified = false,
                blockedForSafety = true,
                detail = "Blocked on protected banking/security/auth screen for your safety."
            )
        }
        val metrics = resources.displayMetrics
        val x = (metrics.widthPixels * xRatio.coerceIn(0.05f, 0.95f))
        val y = (metrics.heightPixels * yRatio.coerceIn(0.05f, 0.95f))
        val path = Path().apply { moveTo(x, y) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, 60L))
            .build()
        return awaitGesture(gesture, "Tap at (${x.toInt()}, ${y.toInt()})")
    }

    suspend fun performLongPressAt(xRatio: Float, yRatio: Float): AccessibilityActionOutcome {
        val root = rootInActiveWindow
        if (isSensitivePackage(root?.packageName?.toString())) {
            return AccessibilityActionOutcome(
                executed = false,
                verified = false,
                blockedForSafety = true,
                detail = "Blocked on protected banking/security/auth screen for your safety."
            )
        }
        val metrics = resources.displayMetrics
        val x = (metrics.widthPixels * xRatio.coerceIn(0.05f, 0.95f))
        val y = (metrics.heightPixels * yRatio.coerceIn(0.05f, 0.95f))
        val path = Path().apply { moveTo(x, y) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, 650L))
            .build()
        return awaitGesture(gesture, "Long press at (${x.toInt()}, ${y.toInt()})")
    }

    fun clickNodeByText(targetText: String): AccessibilityActionOutcome {
        val root = rootInActiveWindow ?: return AccessibilityActionOutcome(
            executed = false,
            verified = false,
            detail = "No active window available to inspect."
        )
        if (isSensitivePackage(root.packageName?.toString())) {
            return AccessibilityActionOutcome(
                executed = false,
                verified = false,
                blockedForSafety = true,
                detail = "Protected security/banking/auth screen detected. Action declined."
            )
        }
        val matches = root.findAccessibilityNodeInfosByText(targetText)
        val node = matches.firstOrNull { !it.isPassword && (it.isClickable || it.parent?.isClickable == true) }
            ?: return AccessibilityActionOutcome(
                executed = false,
                verified = false,
                detail = "No clickable element matching '$targetText' found on current screen."
            )
        val clickable = if (node.isClickable) node else node.parent
        val ok = clickable?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
        return AccessibilityActionOutcome(
            executed = ok,
            verified = ok,
            detail = if (ok) "Tapped element matching '$targetText'." else "Element refused click action."
        )
    }

    fun enterTextInFocusedField(text: String): AccessibilityActionOutcome {
        val root = rootInActiveWindow ?: return AccessibilityActionOutcome(
            executed = false,
            verified = false,
            detail = "No active window found."
        )
        if (isSensitivePackage(root.packageName?.toString())) {
            return AccessibilityActionOutcome(
                executed = false,
                verified = false,
                blockedForSafety = true,
                detail = "Blocked on protected authentication/payment screen."
            )
        }
        val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            ?: findFirstEditable(root)
            ?: return AccessibilityActionOutcome(
                executed = false,
                verified = false,
                detail = "No editable text field detected on the current screen."
            )
        if (focused.isPassword) {
            return AccessibilityActionOutcome(
                executed = false,
                verified = false,
                blockedForSafety = true,
                detail = "Refused to type into a password/OTP field for your safety."
            )
        }
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        val ok = focused.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        val verifiedText = focused.text?.toString()
        val verified = ok && (verifiedText?.contains(text, ignoreCase = true) == true || verifiedText == text)
        return AccessibilityActionOutcome(
            executed = ok,
            verified = verified,
            detail = when {
                verified -> "Entered text and verified field content."
                ok -> "Text command sent, unable to confirm final field content."
                else -> "Field did not accept text input."
            }
        )
    }

    fun getCurrentPackageName(): String? = rootInActiveWindow?.packageName?.toString() ?: _activePackage.value

    private fun findFirstEditable(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.isEditable && node.isVisibleToUser && !node.isPassword) return node
        for (i in 0 until node.childCount) {
            val found = findFirstEditable(node.getChild(i))
            if (found != null) return found
        }
        return null
    }

    private suspend fun dispatchSwipeGesture(
        x1: Float, y1: Float, x2: Float, y2: Float, durationMs: Long, label: String
    ): AccessibilityActionOutcome {
        val path = Path().apply {
            moveTo(x1, y1)
            lineTo(x2, y2)
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, durationMs))
            .build()
        return awaitGesture(gesture, label)
    }

    private suspend fun awaitGesture(
        gesture: GestureDescription,
        label: String
    ): AccessibilityActionOutcome {
        val result = CompletableDeferred<Boolean>()
        val dispatched = dispatchGesture(
            gesture,
            object : GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) {
                    result.complete(true)
                }

                override fun onCancelled(gestureDescription: GestureDescription?) {
                    result.complete(false)
                }
            },
            null
        )
        if (!dispatched) {
            return AccessibilityActionOutcome(
                executed = false,
                verified = false,
                detail = "$label could not be dispatched."
            )
        }
        val completed = withTimeoutOrNull(2500L) { result.await() } ?: false
        return AccessibilityActionOutcome(
            executed = true,
            verified = completed,
            detail = if (completed) "$label gesture completed." else "$label gesture was interrupted or cancelled."
        )
    }

    companion object {
        @Volatile
        var instance: MayaAccessibilityService? = null
            private set

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private val _activePackage = MutableStateFlow<String?>(null)
        val activePackage: StateFlow<String?> = _activePackage.asStateFlow()

        private val _lastWindowChangeMs = MutableStateFlow(0L)
        val lastWindowChangeMs: StateFlow<Long> = _lastWindowChangeMs.asStateFlow()

        private val SENSITIVE_KEYWORDS = listOf(
            "bank", "paytm", "phonepe", "gpay", "tez", "bhim", "upi",
            "wallet", "credential", "keyguard", "biometric", "password", "otp", "authenticator"
        )
    }
}
