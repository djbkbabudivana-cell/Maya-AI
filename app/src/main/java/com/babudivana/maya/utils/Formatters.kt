package com.babudivana.maya.utils

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Formatters {
    private val timeFormat = SimpleDateFormat("hh:mm a", Locale.getDefault())
    private val dateTimeFormat = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())

    fun formatTime(timestampMs: Long): String = timeFormat.format(Date(timestampMs))

    fun formatDateTime(timestampMs: Long): String = dateTimeFormat.format(Date(timestampMs))

    fun formatDuration(durationMs: Long): String {
        val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }

    fun formatFileSize(bytes: Long): String {
        return when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
            else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
        }
    }

    fun formatStorageGb(gb: Double): String = String.format(Locale.US, "%.1f GB", gb)
}
