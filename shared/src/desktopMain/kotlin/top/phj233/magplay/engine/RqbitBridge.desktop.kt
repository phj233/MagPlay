package top.phj233.magplay.engine

actual object RqbitBridge {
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
