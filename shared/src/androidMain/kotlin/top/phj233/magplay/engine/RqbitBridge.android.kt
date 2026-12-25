package top.phj233.magplay.engine

actual object RqbitBridge {
    actual fun start(downloadDir: String, trackersJson: String): String =
        NativeRqbit.nativeStart(downloadDir, trackersJson)

    actual fun stop() = NativeRqbit.nativeStop()

    actual fun port(): Int = NativeRqbit.nativePort()

    actual fun reannounce(requestJson: String): String =
        NativeRqbit.nativeReannounce(requestJson)
}
