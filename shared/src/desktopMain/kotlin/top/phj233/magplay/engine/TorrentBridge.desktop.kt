package top.phj233.magplay.engine

actual object TorrentBridge {
    actual fun start(downloadDir: String, trackersJson: String, configJson: String): String =
        NativeLibtorrent.nativeStart(downloadDir, trackersJson, configJson)

    actual fun updateLimits(limitsJson: String) =
        NativeLibtorrent.nativeUpdateLimits(limitsJson)

    actual fun stop() = NativeLibtorrent.nativeStop()

    actual fun port(): Int = NativeLibtorrent.nativePort()

    actual fun probeTrackers(requestJson: String): String =
        NativeLibtorrent.nativeProbeTrackers(requestJson)

    actual fun reannounce(requestJson: String): String =
        NativeLibtorrent.nativeReannounce(requestJson)

    actual fun notifyNetworkChanged() =
        NativeLibtorrent.nativeNotifyNetworkChanged()

    actual fun diagnoseNetwork(): String =
        NativeLibtorrent.nativeDiagnoseNetwork()
}
