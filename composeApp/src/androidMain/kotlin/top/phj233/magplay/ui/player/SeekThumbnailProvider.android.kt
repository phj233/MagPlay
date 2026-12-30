package top.phj233.magplay.ui.player

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.os.SystemClock
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.milliseconds

/**
 * 进度条/横滑预览缩略图提取器：
 * - 按 1 秒分桶并做 LRU 内存缓存（最多 48 帧，宽 240px）
 * - 严格使用 OPTION_CLOSEST 精确帧解码，避免回退关键帧后缓存成错误秒数；
 *   失败桶仅冷却 3 秒而非永久拉黑，以便后续分片缓冲完成后自动恢复出图
 * - 使用 Mutex 串行复用单个 MediaMetadataRetriever，避免并发 Range 请求冲击播放带宽
 */
internal class SeekThumbnailProvider(streamUrl: String) {
    // 标记为预览请求，防止拖动抓帧时触发主播放流 seek 抢占与 cancel_non_critical
    private val previewUrl: String = if (streamUrl.contains('?')) {
        "$streamUrl&purpose=preview"
    } else {
        "$streamUrl?purpose=preview"
    }
    private val cache = LruCache<Long, ImageBitmap>(48)
    private val failedAtMs = mutableMapOf<Long, Long>()
    private val mutex = Mutex()
    private var retriever: MediaMetadataRetriever? = null
    private var released = false

    suspend fun getFrame(positionMs: Long): ImageBitmap? {
        if (positionMs < 0L || released) return null
        val bucketMs = (positionMs / BUCKET_MS) * BUCKET_MS
        cache.get(bucketMs)?.let { return it }

        val now = SystemClock.elapsedRealtime()
        synchronized(failedAtMs) {
            val failedAt = failedAtMs[bucketMs]
            if (failedAt != null && now - failedAt < FAILURE_COOLDOWN_MS) return null
        }

        return withContext(Dispatchers.IO) {
            withTimeoutOrNull(EXTRACT_TIMEOUT_MS.milliseconds) {
                mutex.withLock {
                    if (released) return@withLock null
                    cache.get(bucketMs)?.let { return@withLock it }

                    val target = ensureRetriever() ?: run {
                        markFailed(bucketMs)
                        return@withLock null
                    }
                    try {
                        val timeUs = bucketMs * 1_000L
                        val raw = target.getScaledFrameAtTime(
                            timeUs,
                            MediaMetadataRetriever.OPTION_CLOSEST,
                            TARGET_WIDTH_PX,
                            TARGET_HEIGHT_PX,
                        )
                        if (raw == null) {
                            markFailed(bucketMs)
                            return@withLock null
                        }
                        val scaled = scaleBitmapIfNeeded(raw)
                        if (scaled !== raw) {
                            raw.recycle()
                        }
                        val image = scaled.asImageBitmap()
                        cache.put(bucketMs, image)
                        synchronized(failedAtMs) { failedAtMs.remove(bucketMs) }
                        image
                    } catch (_: Exception) {
                        markFailed(bucketMs)
                        null
                    }
                }
            }
        }
    }

    private fun markFailed(bucketMs: Long) {
        synchronized(failedAtMs) {
            failedAtMs[bucketMs] = SystemClock.elapsedRealtime()
        }
    }

    private fun ensureRetriever(): MediaMetadataRetriever? {
        retriever?.let { return it }
        return try {
            MediaMetadataRetriever().apply {
                setDataSource(previewUrl, emptyMap())
                retriever = this
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun scaleBitmapIfNeeded(source: Bitmap): Bitmap {
        if (source.width <= TARGET_WIDTH_PX || source.width <= 0 || source.height <= 0) return source
        val ratio = TARGET_WIDTH_PX.toFloat() / source.width.toFloat()
        val targetH = (source.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, TARGET_WIDTH_PX, targetH, true)
    }

    fun release() {
        released = true
        cache.evictAll()
        synchronized(failedAtMs) { failedAtMs.clear() }
        val instance = retriever
        retriever = null
        if (instance != null) {
            try {
                instance.release()
            } catch (_: Exception) {
                // 释放异常忽略，避免影响页面销毁
            }
        }
    }

    private companion object {
        const val BUCKET_MS = 1_000L
        const val TARGET_WIDTH_PX = 240
        const val TARGET_HEIGHT_PX = 135
        const val EXTRACT_TIMEOUT_MS = 2_000L
        const val FAILURE_COOLDOWN_MS = 3_000L
    }
}
