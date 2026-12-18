package com.babudivana.maya.permissions

import android.Manifest
import android.app.KeyguardManager
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.babudivana.maya.device.accessibility.MayaAccessibilityService
import com.babudivana.maya.device.admin.MayaDeviceAdminReceiver

data class PermissionSnapshot(
    val hasMicrophone: Boolean,
    val hasNotifications: Boolean,
    val hasAccessibility: Boolean,
    val accessibilityConnected: Boolean,
    val isDeviceAdminActive: Boolean,
    val isIgnoringBatteryOptimizations: Boolean,
    val isDeviceLocked: Boolean
)

object PermissionHelper {

    fun hasMicrophonePermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun isAccessibilityEnabledInSettings(context: Context): Boolean {
        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val expected = ComponentName(context, MayaAccessibilityService::class.java).flattenToString()
        val expectedShort = ComponentName(context, MayaAccessibilityService::class.java).flattenToShortString()
        return enabledServices.split(':').any {
            it.equals(expected, ignoreCase = true) || it.equals(expectedShort, ignoreCase = true)
        }
    }

    fun isDeviceAdminActive(context: Context): Boolean {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
            ?: return false
        val component = ComponentName(context, MayaDeviceAdminReceiver::class.java)
        val active = dpm.isAdminActive(component)
        MayaDeviceAdminReceiver.syncState(active)
        return active
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun isDeviceLocked(context: Context): Boolean {
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager ?: return false
        return km.isKeyguardLocked
    }

    fun snapshot(context: Context): PermissionSnapshot = PermissionSnapshot(
        hasMicrophone = hasMicrophonePermission(context),
        hasNotifications = hasNotificationPermission(context),
        hasAccessibility = isAccessibilityEnabledInSettings(context),
        accessibilityConnected = MayaAccessibilityService.isConnected.value,
        isDeviceAdminActive = isDeviceAdminActive(context),
        isIgnoringBatteryOptimizations = isIgnoringBatteryOptimizations(context),
        isDeviceLocked = isDeviceLocked(context)
    )

    fun openAccessibilitySettings(context: Context) {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openDeviceAdminActivation(context: Context) {
        val component = ComponentName(context, MayaDeviceAdminReceiver::class.java)
        val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, component)
            putExtra(
                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                "Maya AI uses Device Admin strictly to lock your screen when you say 'Hey Maya, phone lock karo'."
            )
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun deactivateDeviceAdmin(context: Context) {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager ?: return
        val component = ComponentName(context, MayaDeviceAdminReceiver::class.java)
        runCatching {
            if (dpm.isAdminActive(component)) {
                dpm.removeActiveAdmin(component)
            }
            MayaDeviceAdminReceiver.syncState(false)
        }
    }

    fun openBatteryOptimizationSettings(context: Context) {
        val direct = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val fallback = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(direct) }
            .onFailure { runCatching { context.startActivity(fallback) } }
    }

    fun openAppDetailsSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }
}
