package com.babudivana.maya.device.actions

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import com.babudivana.maya.device.accessibility.AccessibilityActionOutcome
import com.babudivana.maya.device.accessibility.MayaAccessibilityService
import com.babudivana.maya.device.admin.MayaDeviceAdminReceiver
import com.babudivana.maya.permissions.PermissionHelper
import com.example.MainActivity
import kotlinx.coroutines.delay

data class InstalledAppInfo(
    val label: String,
    val packageName: String
)

data class DeviceActionResult(
    val actionName: String,
    val attempted: Boolean,
    val verified: Boolean,
    val needsPermission: Boolean = false,
    val blockedForSafety: Boolean = false,
    val detail: String
)

class DeviceController(private val context: Context) {

    @Volatile
    var isTorchOn: Boolean = false
        private set

    fun getInstalledLaunchableApps(): List<InstalledAppInfo> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
        return resolveInfos.mapNotNull { info ->
            val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
            if (pkg == context.packageName) return@mapNotNull null
            val label = info.loadLabel(pm)?.toString().orEmpty().ifBlank { pkg }
            InstalledAppInfo(label = label, packageName = pkg)
        }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    suspend fun openApp(query: String): DeviceActionResult {
        val clean = query.trim().lowercase()
        val apps = getInstalledLaunchableApps()

        val targetPackage = KNOWN_APP_PACKAGES.entries
            .firstOrNull { (alias, _) -> clean.contains(alias) }
            ?.value
            ?.firstOrNull { pkg -> apps.any { it.packageName == pkg } }

        val match = when {
            targetPackage != null -> apps.firstOrNull { it.packageName == targetPackage }
            else -> apps.firstOrNull {
                it.label.lowercase() == clean ||
                    it.label.lowercase().contains(clean) ||
                    it.packageName.lowercase().contains(clean)
            }
        }

        if (match == null) {
            return when {
                clean.contains("maya") -> returnToMaya()
                clean.contains("setting") || clean.contains("सेटिंग") -> openSystemIntent(
                    Intent(Settings.ACTION_SETTINGS), "System Settings"
                )
                clean.contains("wifi") || clean.contains("wi-fi") -> openSystemIntent(
                    Intent(Settings.ACTION_WIFI_SETTINGS), "Wi-Fi Settings"
                )
                clean.contains("bluetooth") -> openSystemIntent(
                    Intent(Settings.ACTION_BLUETOOTH_SETTINGS), "Bluetooth Settings"
                )
                clean.contains("display") || clean.contains("brightness") -> openDisplaySettings()
                clean.contains("sound") || clean.contains("volume") -> openSoundSettings()
                clean.contains("camera") || clean.contains("कैमरा") -> openSystemIntent(
                    Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA), "Camera"
                )
                else -> DeviceActionResult(
                    actionName = "open_app:$query",
                    attempted = false,
                    verified = false,
                    detail = "Installed app '$query' not found on this device."
                )
            }
        }

        return openAppByPackage(match.packageName, match.label)
    }

    suspend fun openAppByPackage(packageName: String, label: String = packageName): DeviceActionResult {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
            ?: return DeviceActionResult(
                actionName = "open_app:$label",
                attempted = false,
                verified = false,
                detail = "No launch intent available for $label ($packageName)."
            )

        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val launched = runCatching {
            context.startActivity(launchIntent)
            true
        }.getOrElse { e ->
            return DeviceActionResult(
                actionName = "open_app:$label",
                attempted = true,
                verified = false,
                detail = "Failed to launch $label: ${e.localizedMessage ?: "unknown error"}"
            )
        }

        if (!launched) {
            return DeviceActionResult(
                actionName = "open_app:$label",
                attempted = true,
                verified = false,
                detail = "Android refused launch intent for $label."
            )
        }

        val service = MayaAccessibilityService.instance
        if (service != null) {
            delay(850L)
            val foregroundPkg = service.getCurrentPackageName()
            val verified = foregroundPkg.equals(packageName, ignoreCase = true)
            return DeviceActionResult(
                actionName = "open_app:$label",
                attempted = true,
                verified = verified,
                detail = if (verified) {
                    "$label ($packageName) launch verified in foreground."
                } else {
                    "Launch intent sent for $label, foreground package is '${foregroundPkg ?: "unknown"}'."
                }
            )
        }

        return DeviceActionResult(
            actionName = "open_app:$label",
            attempted = true,
            verified = false,
            detail = "Launch intent sent for $label. Enable Accessibility Service to verify foreground opening."
        )
    }

    fun returnToMaya(): DeviceActionResult {
        val intent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        return openSystemIntent(intent, "Return to Maya")
    }

    fun openUrl(url: String): DeviceActionResult {
        val normalized = if (url.startsWith("http://") || url.startsWith("https://")) url else "https://$url"
        return openSystemIntent(Intent(Intent.ACTION_VIEW, Uri.parse(normalized)), "Open URL")
    }

    fun searchWebInChrome(query: String): DeviceActionResult {
        val encoded = Uri.encode(query.trim())
        val searchUri = Uri.parse("https://www.google.com/search?q=$encoded")
        val chromeIntent = Intent(Intent.ACTION_VIEW, searchUri).apply {
            `package` = "com.android.chrome"
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(chromeIntent)
            DeviceActionResult(
                actionName = "web_search:$query",
                attempted = true,
                verified = true,
                detail = "Opened Google search for '$query' in Chrome."
            )
        }.getOrElse {
            openSystemIntent(Intent(Intent.ACTION_VIEW, searchUri), "Google Search: $query")
        }
    }

    // Flashlight via CameraManager.setTorchMode (does NOT require CAMERA permission on API 23+)
    fun setFlashlight(enable: Boolean): DeviceActionResult {
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            ?: return DeviceActionResult("flashlight", false, false, detail = "Camera service unavailable.")
        return runCatching {
            val torchCameraId = cm.cameraIdList.firstOrNull { id ->
                val chars = cm.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val isBack = chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
                hasFlash && isBack
            } ?: cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return DeviceActionResult("flashlight", false, false, detail = "No flashlight hardware detected.")

            cm.setTorchMode(torchCameraId, enable)
            isTorchOn = enable
            DeviceActionResult(
                actionName = "flashlight",
                attempted = true,
                verified = true,
                detail = if (enable) "Flashlight turned ON." else "Flashlight turned OFF."
            )
        }.getOrElse { e ->
            DeviceActionResult(
                actionName = "flashlight",
                attempted = true,
                verified = false,
                detail = "Could not control flashlight: ${e.localizedMessage ?: "busy or unavailable"}"
            )
        }
    }

    // Screen Lock via DevicePolicyManager.lockNow()
    fun lockScreen(): DeviceActionResult {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
            ?: return DeviceActionResult("lock_screen", false, false, detail = "DevicePolicyManager unavailable.")
        val component = ComponentName(context, MayaDeviceAdminReceiver::class.java)
        if (!dpm.isAdminActive(component)) {
            return DeviceActionResult(
                actionName = "lock_screen",
                attempted = false,
                verified = false,
                needsPermission = true,
                detail = "Device Administrator permission is required to lock the screen. Activate 'Maya Screen Lock Admin' in Permissions Dashboard."
            )
        }
        return runCatching {
            dpm.lockNow()
            DeviceActionResult(
                actionName = "lock_screen",
                attempted = true,
                verified = true,
                detail = "Device screen lock executed via DevicePolicyManager."
            )
        }.getOrElse { e ->
            DeviceActionResult(
                actionName = "lock_screen",
                attempted = true,
                verified = false,
                detail = "Failed to lock screen: ${e.localizedMessage}"
            )
        }
    }

    // Supported Android Alarm Intent
    fun setAlarm(hour: Int, minute: Int, label: String = "Maya Alarm"): DeviceActionResult {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour.coerceIn(0, 23))
            putExtra(AlarmClock.EXTRA_MINUTES, minute.coerceIn(0, 59))
            putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return openSystemIntent(intent, "Set Alarm (${String.format("%02d:%02d", hour, minute)})")
    }

    // Supported Android Timer Intent
    fun setTimer(seconds: Int, label: String = "Maya Timer"): DeviceActionResult {
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, seconds.coerceAtLeast(5))
            putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return openSystemIntent(intent, "Set Timer (${seconds}s)")
    }

    // Native AudioManager Volume Controls
    fun adjustVolume(action: String): DeviceActionResult {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return DeviceActionResult("volume", false, false, detail = "AudioManager unavailable.")
        val stream = AudioManager.STREAM_MUSIC
        return runCatching {
            when (action.lowercase()) {
                "up" -> am.adjustStreamVolume(stream, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                "down" -> am.adjustStreamVolume(stream, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                "mute" -> am.adjustStreamVolume(stream, AudioManager.ADJUST_MUTE, AudioManager.FLAG_SHOW_UI)
                "unmute" -> am.adjustStreamVolume(stream, AudioManager.ADJUST_UNMUTE, AudioManager.FLAG_SHOW_UI)
                "max" -> {
                    val max = am.getStreamMaxVolume(stream)
                    am.setStreamVolume(stream, max, AudioManager.FLAG_SHOW_UI)
                }
                else -> am.adjustStreamVolume(stream, AudioManager.ADJUST_SAME, AudioManager.FLAG_SHOW_UI)
            }
            val current = am.getStreamVolume(stream)
            val max = am.getStreamMaxVolume(stream)
            DeviceActionResult(
                actionName = "volume:$action",
                attempted = true,
                verified = true,
                detail = "Media volume adjusted ($action): $current / $max."
            )
        }.getOrElse { e ->
            DeviceActionResult(
                actionName = "volume:$action",
                attempted = true,
                verified = false,
                detail = "Could not adjust volume: ${e.localizedMessage}"
            )
        }
    }

    fun openDisplaySettings(): DeviceActionResult =
        openSystemIntent(Intent(Settings.ACTION_DISPLAY_SETTINGS), "Display / Brightness Settings")

    fun openSoundSettings(): DeviceActionResult =
        openSystemIntent(Intent(Settings.ACTION_SOUND_SETTINGS), "Sound & Volume Settings")

    private fun openSystemIntent(intent: Intent, label: String): DeviceActionResult {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(intent)
            DeviceActionResult(
                actionName = "intent:$label",
                attempted = true,
                verified = true,
                detail = "$label intent dispatched successfully."
            )
        }.getOrElse {
            DeviceActionResult(
                actionName = "intent:$label",
                attempted = true,
                verified = false,
                detail = "Could not open $label: ${it.localizedMessage}"
            )
        }
    }

    private fun requireAccessibility(actionName: String): MayaAccessibilityService? =
        MayaAccessibilityService.instance

    private fun mapOutcome(actionName: String, out: AccessibilityActionOutcome) = DeviceActionResult(
        actionName = actionName,
        attempted = out.executed,
        verified = out.verified,
        blockedForSafety = out.blockedForSafety,
        detail = out.detail
    )

    private fun missingAccessibility(actionName: String): DeviceActionResult {
        val enabled = PermissionHelper.isAccessibilityEnabledInSettings(context)
        return DeviceActionResult(
            actionName = actionName,
            attempted = false,
            verified = false,
            needsPermission = true,
            detail = if (enabled) {
                "Accessibility service is toggled on but not connected yet. Re-toggle 'Maya AI Control' in Accessibility settings."
            } else {
                "Accessibility permission is required to perform '$actionName'. Enable 'Maya AI Control' in Settings."
            }
        )
    }

    fun goHome(): DeviceActionResult {
        val s = requireAccessibility("home") ?: return missingAccessibility("home")
        return mapOutcome("home", s.performHome())
    }

    fun goBack(): DeviceActionResult {
        val s = requireAccessibility("back") ?: return missingAccessibility("back")
        return mapOutcome("back", s.performBack())
    }

    fun openRecents(): DeviceActionResult {
        val s = requireAccessibility("recents") ?: return missingAccessibility("recents")
        return mapOutcome("recents", s.performRecents())
    }

    fun openNotifications(): DeviceActionResult {
        val s = requireAccessibility("notifications") ?: return missingAccessibility("notifications")
        return mapOutcome("notifications", s.performNotifications())
    }

    fun openQuickSettings(): DeviceActionResult {
        val s = requireAccessibility("quick_settings") ?: return missingAccessibility("quick_settings")
        return mapOutcome("quick_settings", s.performQuickSettings())
    }

    fun takeScreenshot(): DeviceActionResult {
        val s = requireAccessibility("screenshot") ?: return missingAccessibility("screenshot")
        return mapOutcome("screenshot", s.performScreenshot())
    }

    suspend fun scroll(direction: String): DeviceActionResult {
        val s = requireAccessibility("scroll_$direction") ?: return missingAccessibility("scroll_$direction")
        return mapOutcome("scroll_$direction", s.performScroll(direction))
    }

    suspend fun swipe(direction: String): DeviceActionResult {
        val s = requireAccessibility("swipe_$direction") ?: return missingAccessibility("swipe_$direction")
        return mapOutcome("swipe_$direction", s.performSwipe(direction))
    }

    suspend fun tapAt(xRatio: Float, yRatio: Float): DeviceActionResult {
        val s = requireAccessibility("tap") ?: return missingAccessibility("tap")
        return mapOutcome("tap", s.performTapAt(xRatio, yRatio))
    }

    suspend fun longPressAt(xRatio: Float, yRatio: Float): DeviceActionResult {
        val s = requireAccessibility("long_press") ?: return missingAccessibility("long_press")
        return mapOutcome("long_press", s.performLongPressAt(xRatio, yRatio))
    }

    fun clickText(text: String): DeviceActionResult {
        val s = requireAccessibility("click_text") ?: return missingAccessibility("click_text")
        return mapOutcome("click_text", s.clickNodeByText(text))
    }

    fun typeText(text: String): DeviceActionResult {
        val s = requireAccessibility("type_text") ?: return missingAccessibility("type_text")
        return mapOutcome("type_text", s.enterTextInFocusedField(text))
    }

    companion object {
        private val KNOWN_APP_PACKAGES = mapOf(
            "youtube" to listOf("com.google.android.youtube"),
            "यूट्यूब" to listOf("com.google.android.youtube"),
            "whatsapp" to listOf("com.whatsapp", "com.whatsapp.w4b"),
            "व्हाट्सएप" to listOf("com.whatsapp"),
            "chrome" to listOf("com.android.chrome"),
            "क्रोम" to listOf("com.android.chrome"),
            "instagram" to listOf("com.instagram.android"),
            "telegram" to listOf("org.telegram.messenger"),
            "maps" to listOf("com.google.android.apps.maps"),
            "spotify" to listOf("com.spotify.music"),
            "gmail" to listOf("com.google.android.gm"),
            "play store" to listOf("com.android.vending"),
            "calendar" to listOf("com.google.android.calendar"),
            "clock" to listOf("com.google.android.deskclock"),
            "calculator" to listOf("com.google.android.calculator")
        )
    }
}
