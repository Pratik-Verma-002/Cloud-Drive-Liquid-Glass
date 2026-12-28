package com.glarry.filemanager.core.common

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ln
import kotlin.math.pow

object Formatters {
    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        val digitGroups = (ln(bytes.toDouble()) / ln(1024.0)).toInt().coerceIn(0, units.size - 1)
        val value = bytes / 1024.0.pow(digitGroups.toDouble())
        return if (digitGroups == 0) {
            "$bytes B"
        } else {
            String.format(Locale.US, "%.1f %s", value, units[digitGroups])
        }
    }

    fun formatDate(timestamp: Long): String {
        if (timestamp <= 0) return "Unknown"
        val now = System.currentTimeMillis()
        val diff = now - timestamp
        val oneDay = 24 * 60 * 60 * 1000L

        return when {
            diff < 60 * 1000L -> "Just now"
            diff < 60 * 60 * 1000L -> "${diff / (60 * 1000L)}m ago"
            diff < oneDay -> "${diff / (60 * 60 * 1000L)}h ago"
            diff < 2 * oneDay -> "Yesterday"
            diff < 7 * oneDay -> SimpleDateFormat("EEE, h:mm a", Locale.getDefault()).format(Date(timestamp))
            else -> SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(timestamp))
        }
    }

    fun formatDuration(durationMs: Long): String {
        val totalSecs = durationMs / 1000
        val minutes = totalSecs / 60
        val seconds = totalSecs % 60
        return String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }

    /** Integer progress in 0..100 without overflow or prematurely reporting 100% before completion. */
    fun progressPercent(done: Long, total: Long): Int {
        if (total <= 0L || done <= 0L) return 0
        if (done >= total) return 100
        return ((done.toDouble() / total.toDouble()) * 100.0).toInt().coerceIn(0, 99)
    }

    /** Formats progress as "42% done • 58% left" with an optional parenthetical detail. */
    fun formatProgressSummary(percent: Int, detail: String? = null): String {
        val clamped = percent.coerceIn(0, 100)
        val remaining = 100 - clamped
        val base = "$clamped% done • $remaining% left"
        return if (detail.isNullOrBlank()) base else "$base ($detail)"
    }
}
