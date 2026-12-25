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
}
