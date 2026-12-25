package top.phj233.magplay.util

import kotlin.math.roundToInt

object FormatUtils {
    private val units = arrayOf("B", "KB", "MB", "GB", "TB")

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        var value = bytes.toDouble()
        var unitIndex = 0
        while (value >= 1024.0 && unitIndex < units.lastIndex) {
            value /= 1024.0
            unitIndex++
        }
        return if (unitIndex == 0) {
            "$bytes B"
        } else {
            val rounded = (value * 10.0).roundToInt() / 10.0
            "$rounded ${units[unitIndex]}"
        }
    }

    fun formatSpeed(bytesPerSec: Long): String = "${formatBytes(bytesPerSec)}/s"

    fun formatPercent(progress: Float): String {
        val clamped = progress.coerceIn(0f, 1f)
        return "${(clamped * 100f).roundToInt()}%"
    }

    fun formatDuration(ms: Long): String {
        val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        val mm = minutes.toString().padStart(2, '0')
        val ss = seconds.toString().padStart(2, '0')
        return if (hours > 0L) "$hours:$mm:$ss" else "$mm:$ss"
    }
}
