@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package top.phj233.magplay.engine

import kotlinx.cinterop.toKString
import top.phj233.magplay.native.rqbit.magplay_engine_port
import top.phj233.magplay.native.rqbit.magplay_engine_start
import top.phj233.magplay.native.rqbit.magplay_engine_stop
import top.phj233.magplay.native.rqbit.magplay_free_string
import top.phj233.magplay.native.rqbit.magplay_reannounce

actual object RqbitBridge {
    actual fun start(downloadDir: String, trackersJson: String): String {
        val ptr = magplay_engine_start(downloadDir, trackersJson) ?: error("magplay_engine_start 返回空指针")
        return try {
            ptr.toKString()
        } finally {
            magplay_free_string(ptr)
        }
    }

    actual fun stop() {
        magplay_engine_stop()
    }

    actual fun port(): Int = magplay_engine_port().toInt()

    actual fun reannounce(requestJson: String): String {
        val ptr = magplay_reannounce(requestJson) ?: error("magplay_reannounce 返回空指针")
        return try {
            ptr.toKString()
        } finally {
            magplay_free_string(ptr)
        }
    }
}
