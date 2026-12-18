package com.babudivana.maya.core

import android.app.ActivityManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Environment
import android.os.StatFs
import java.io.File

data class DeviceHardwareReport(
    val manufacturer: String,
    val model: String,
    val androidVersion: String,
    val apiLevel: Int,
    val abiList: String,
    val cpuCores: Int,
    val totalRamMb: Long,
    val availableRamMb: Long,
    val totalStorageGb: Double,
    val freeStorageGb: Double,
    val isOnline: Boolean,
    val networkType: String,
    val recommendedOfflineTier: String
)

object DeviceInfoHelper {

    fun inspectDevice(context: Context): DeviceHardwareReport {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(memInfo)
        val totalRamMb = memInfo.totalMem / (1024L * 1024L)
        val availableRamMb = memInfo.availMem / (1024L * 1024L)

        val statFs = StatFs(Environment.getDataDirectory().path)
        val totalStorageGb = (statFs.blockCountLong * statFs.blockSizeLong) / (1024.0 * 1024.0 * 1024.0)
        val freeStorageGb = (statFs.availableBlocksLong * statFs.blockSizeLong) / (1024.0 * 1024.0 * 1024.0)

        val (isOnline, netType) = getNetworkStatus(context)

        val recommendedTier = when {
            totalRamMb >= 7500 && freeStorageGb >= 10.0 -> "High (Ready for 3B-4B quantized local models + fast hybrid)"
            totalRamMb >= 4000 && freeStorageGb >= 4.0 -> "Balanced (Rule engine + compact 1B-2B local model tier)"
            else -> "Lite (Lightweight local intent engine + online Gemini fallback)"
        }

        return DeviceHardwareReport(
            manufacturer = Build.MANUFACTURER.replaceFirstChar { it.uppercase() },
            model = Build.MODEL,
            androidVersion = Build.VERSION.RELEASE ?: "Unknown",
            apiLevel = Build.VERSION.SDK_INT,
            abiList = Build.SUPPORTED_ABIS.joinToString(", "),
            cpuCores = Runtime.getRuntime().availableProcessors(),
            totalRamMb = totalRamMb,
            availableRamMb = availableRamMb,
            totalStorageGb = totalStorageGb,
            freeStorageGb = freeStorageGb,
            isOnline = isOnline,
            networkType = netType,
            recommendedOfflineTier = recommendedTier
        )
    }

    fun getNetworkStatus(context: Context): Pair<Boolean, String> {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false to "Unavailable"
        val activeNetwork = cm.activeNetwork ?: return false to "Offline"
        val caps = cm.getNetworkCapabilities(activeNetwork) ?: return false to "Offline"
        val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        val type = when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile Data"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> if (hasInternet) "Connected" else "Offline"
        }
        return (hasInternet || caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) to type
    }

    fun getCacheSizeBytes(context: Context): Long {
        return folderSize(context.cacheDir) + (context.externalCacheDir?.let { folderSize(it) } ?: 0L)
    }

    fun clearAppCache(context: Context): Boolean {
        return runCatching {
            context.cacheDir.deleteRecursively()
            context.cacheDir.mkdirs()
            context.externalCacheDir?.let {
                it.deleteRecursively()
                it.mkdirs()
            }
            true
        }.getOrDefault(false)
    }

    private fun folderSize(file: File?): Long {
        if (file == null || !file.exists()) return 0L
        if (file.isFile) return file.length()
        return file.listFiles()?.sumOf { folderSize(it) } ?: 0L
    }
}
