package top.phj233.magplay.util

object MediaFileClassifier {
    private val videoExtensions = setOf(
        "mp4", "mkv", "avi", "mov", "webm", "flv", "wmv", "m4v", "ts", "m2ts", "rmvb", "3gp"
    )

    private val audioExtensions = setOf(
        "mp3", "flac", "aac", "ogg", "opus", "wav", "m4a", "wma"
    )

    fun extensionOf(fileName: String): String {
        val dot = fileName.lastIndexOf('.')
        return if (dot in 0 until fileName.lastIndex) {
            fileName.substring(dot + 1).lowercase()
        } else {
            ""
        }
    }

    fun isVideo(fileName: String): Boolean = extensionOf(fileName) in videoExtensions

    fun isAudio(fileName: String): Boolean = extensionOf(fileName) in audioExtensions
}
