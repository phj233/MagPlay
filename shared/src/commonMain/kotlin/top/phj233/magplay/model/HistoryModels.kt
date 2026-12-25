package top.phj233.magplay.model

import kotlinx.serialization.Serializable

@Serializable
data class MagnetHistory(
    val id: Long,
    val title: String,
    val magnetLink: String,
    val infoHash: String,
    val totalSize: Long = 0L,
    val fileCount: Int = 0,
    val note: String = "",
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
)
