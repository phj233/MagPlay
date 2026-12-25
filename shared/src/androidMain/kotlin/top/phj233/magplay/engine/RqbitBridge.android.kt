package top.phj233.magplay.engine

import android.content.Context

actual object RqbitBridge {
    /**
     * 初始化 Android 平台 TLS 证书校验器，避免 librqbit 请求 HTTPS Tracker 时触发 panic。
     */
    fun initTls(context: Context) {
        NativeRqbit.nativeInitTls(context.applicationContext)
    }

    actual fun start(downloadDir: String, trackersJson: String, configJson: String): String =
        NativeRqbit.nativeStart(downloadDir, trackersJson, configJson)

    actual fun updateLimits(limitsJson: String) =
        NativeRqbit.nativeUpdateLimits(limitsJson)

    actual fun stop() = NativeRqbit.nativeStop()

    actual fun port(): Int = NativeRqbit.nativePort()

    actual fun probeTrackers(requestJson: String): String =
        NativeRqbit.nativeProbeTrackers(requestJson)

    actual fun reannounce(requestJson: String): String =
        NativeRqbit.nativeReannounce(requestJson)
}
