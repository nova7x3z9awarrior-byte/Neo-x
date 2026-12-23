package com.example.utils

import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

fun formatDurationSeconds(seconds: Double): String {
    val totalSec = seconds.coerceAtLeast(0.0).roundToLong()
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) {
        String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    } else {
        String.format(Locale.US, "%02d:%02d", m, s)
    }
}

fun formatDurationMs(ms: Long): String = formatDurationSeconds(ms / 1000.0)

fun formatSignedDeltaSeconds(deltaSec: Double): String {
    val sign = if (deltaSec >= 0) "+" else "-"
    return "$sign${formatDurationSeconds(abs(deltaSec))}"
}

fun formatLockoutSeconds(totalSeconds: Int): String {
    val sec = totalSeconds.coerceAtLeast(0)
    val h = sec / 3600
    val m = (sec % 3600) / 60
    val s = sec % 60
    return when {
        h > 0 && m > 0 -> "${h}h ${m}m"
        h > 0 -> "${h}h"
        m > 0 -> "${m}m ${s.toString().padStart(2, '0')}s"
        else -> "${s}s"
    }
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "—"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
        mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
        else -> String.format(Locale.US, "%.0f KB", kb)
    }
}

fun formatResolutionTag(width: Int, height: Int): String {
    if (width <= 0 || height <= 0) return ""
    val maxDim = maxOf(width, height)
    val minDim = minOf(width, height)
    return when {
        maxDim >= 3800 || minDim >= 2100 -> "4K"
        maxDim >= 2500 || minDim >= 1400 -> "2K"
        maxDim >= 1900 || minDim >= 1060 -> "1080p"
        maxDim >= 1260 || minDim >= 700 -> "720p"
        minDim >= 480 -> "480p"
        else -> "${width}×${height}"
    }
}
