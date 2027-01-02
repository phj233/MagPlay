package top.phj233.magplay.ui.player

import java.awt.Desktop
import java.io.File
import java.net.URI
import java.util.concurrent.TimeUnit

internal data class ExternalPlayerSpec(
    val name: String,
    val buildArgs: (url: String, title: String, startSeconds: Long) -> List<String>,
)

/**
 * 桌面端外部播放器动态探测与启动（零硬编码路径）：
 * - Windows：优先 PotPlayer，通过注册表 App Paths / Uninstall 与 PATH 自动定位
 * - macOS：通过 PATH 与 Spotlight (mdfind) / LaunchServices (open -Ra) 自动定位
 * - Linux：通过 PATH 与 Flatpak 自动定位
 */
internal object ExternalPlayerLauncher {
    @Volatile
    private var cached: ExternalPlayerSpec? = null

    @Volatile
    private var detectedOnce: Boolean = false

    fun detectOrCached(): ExternalPlayerSpec? {
        if (detectedOnce) return cached
        synchronized(this) {
            if (!detectedOnce) {
                cached = detect()
                detectedOnce = true
            }
            return cached
        }
    }

    fun launch(url: String, title: String, startPositionMs: Long, fallbackErrorPrefix: String): String? {
        val player = detectOrCached()
        return try {
            if (player != null) {
                val startSec = (startPositionMs / 1_000L).coerceAtLeast(0L)
                // 丢弃 stdout/stderr，避免 ffplay 等持续输出日志填满管道缓冲区导致播放卡死
                ProcessBuilder(player.buildArgs(url, title, startSec))
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .redirectError(ProcessBuilder.Redirect.DISCARD)
                    .start()
            } else {
                Desktop.getDesktop().browse(URI(url))
            }
            null
        } catch (err: Exception) {
            fallbackErrorPrefix.replace("%1\$s", err.message ?: err.javaClass.simpleName)
        }
    }

    private fun detect(): ExternalPlayerSpec? {
        val osName = System.getProperty("os.name").orEmpty()
        val isWindows = osName.contains("win", ignoreCase = true)
        val isMac = osName.contains("mac", ignoreCase = true)

        // 1. Windows 优先检测 PotPlayer（注册表 App Paths / Uninstall -> PATH）
        if (isWindows) {
            val potExes = listOf("PotPlayerMini64.exe", "PotPlayer64.exe", "PotPlayerMini.exe", "PotPlayer.exe")
            findWindowsExecutable(potExes, uninstallHint = "PotPlayer")?.let { potPath ->
                return ExternalPlayerSpec("PotPlayer") { url, _, startSec ->
                    buildList {
                        add(potPath)
                        add(url)
                        if (startSec > 0L) add("/seek=$startSec")
                    }
                }
            }
        }

        // 2. macOS 优先检测 IINA（通过 Spotlight / LaunchServices 动态定位）
        if (isMac && (findMacAppBundle("com.colliderli.iina") != null || isMacAppRegistered("IINA"))) {
            return ExternalPlayerSpec("IINA") { url, _, _ ->
                listOf("open", "-a", "IINA", url)
            }
        }

        // 3. mpv（PATH -> Windows 注册表 / macOS Bundle / Linux Flatpak）
        findCrossPlatformPlayer(
            isWindows = isWindows,
            isMac = isMac,
            displayName = "mpv",
            binName = "mpv",
            macBundleId = "io.mpv",
            macExecName = "mpv",
            flatpakId = "io.mpv.Mpv",
            seekFlag = "--start=",
        )?.let { return it }

        // 4. VLC（PATH -> Windows 注册表 / macOS Bundle / Linux Flatpak）
        findCrossPlatformPlayer(
            isWindows = isWindows,
            isMac = isMac,
            displayName = "VLC",
            binName = "vlc",
            macBundleId = "org.videolan.vlc",
            macExecName = "VLC",
            flatpakId = "org.videolan.VLC",
            seekFlag = "--start-time=",
        )?.let { return it }

        // 5. ffplay（PATH）
        findExecutableInPath("ffplay", isWindows)?.let { ffplayPath ->
            return ExternalPlayerSpec("ffplay") { url, title, startSec ->
                buildList {
                    add(ffplayPath)
                    add("-autoexit")
                    if (title.isNotBlank()) {
                        add("-window_title")
                        add(title)
                    }
                    if (startSec > 0L) {
                        add("-ss")
                        add(startSec.toString())
                    }
                    add(url)
                }
            }
        }

        return null
    }

    private fun findCrossPlatformPlayer(
        isWindows: Boolean,
        isMac: Boolean,
        displayName: String,
        binName: String,
        macBundleId: String,
        macExecName: String,
        flatpakId: String,
        seekFlag: String,
    ): ExternalPlayerSpec? {
        val binPath = when {
            isWindows -> findWindowsExecutable(listOf("$binName.exe"), uninstallHint = displayName)
            isMac -> findExecutableInPath(binName, isWindows = false)
                ?: findMacAppBundle(macBundleId)
                    ?.let { File(it, "Contents/MacOS/$macExecName").takeIf(File::isFile)?.absolutePath }
            else -> findExecutableInPath(binName, isWindows = false)
        }
        val prefix = when {
            binPath != null -> listOf(binPath)
            !isWindows && !isMac && isFlatpakAppInstalled(flatpakId) -> listOf("flatpak", "run", flatpakId)
            else -> return null
        }
        return ExternalPlayerSpec(displayName) { url, _, startSec ->
            buildList {
                addAll(prefix)
                if (startSec > 0L) add("$seekFlag$startSec")
                add(url)
            }
        }
    }

    private fun findWindowsExecutable(exeNames: List<String>, uninstallHint: String): String? {
        for (exe in exeNames) {
            for (hive in listOf("HKLM", "HKCU")) {
                queryRegistryAppPath(hive, exe)?.let { return it }
            }
        }
        for (exe in exeNames) {
            val base = exe.removeSuffix(".exe")
            findExecutableInPath(base, isWindows = true)?.let { return it }
        }
        return queryRegistryUninstall(uninstallHint, exeNames)
    }

    private fun queryRegistryAppPath(hive: String, exeName: String): String? {
        val key = "$hive\\SOFTWARE\\Microsoft\\Windows\\CurrentVersion\\App Paths\\$exeName"
        val output = runProbe("reg", "query", key, "/ve") ?: return null
        val match = Regex("""REG_(?:EXPAND_)?SZ\s+(.+)""").find(output) ?: return null
        val rawPath = match.groupValues[1].trim().trim('"')
        return rawPath.takeIf { it.isNotEmpty() && File(it).isFile }
    }

    private fun queryRegistryUninstall(nameHint: String, exeNames: List<String>): String? {
        val roots = listOf(
            "HKLM\\SOFTWARE\\Microsoft\\Windows\\CurrentVersion\\Uninstall",
            "HKLM\\SOFTWARE\\WOW6432Node\\Microsoft\\Windows\\CurrentVersion\\Uninstall",
            "HKCU\\SOFTWARE\\Microsoft\\Windows\\CurrentVersion\\Uninstall",
        )
        val regValueRegex = Regex("""^\s*(DisplayName|InstallLocation|DisplayIcon)\s+REG_(?:EXPAND_)?SZ\s+(.+)$""")
        val matchedKeys = linkedSetOf<String>()
        for (root in roots) {
            val output = runProbe("reg", "query", root, "/s", "/f", nameHint, "/d") ?: continue
            output.lineSequence()
                .map { it.trim() }
                .filter { it.startsWith("HKEY_", ignoreCase = true) }
                .forEach { matchedKeys += it }
        }
        for (subKey in matchedKeys) {
            val detail = runProbe("reg", "query", subKey) ?: continue
            var displayNameMatched = false
            var installDir: String? = null
            var displayIcon: String? = null
            for (line in detail.lineSequence()) {
                val match = regValueRegex.find(line) ?: continue
                val value = match.groupValues[2].trim().trim('"')
                when (match.groupValues[1]) {
                    "DisplayName" -> if (value.contains(nameHint, ignoreCase = true)) displayNameMatched = true
                    "InstallLocation" -> installDir = value
                    "DisplayIcon" -> displayIcon = value
                }
            }
            if (!displayNameMatched) continue
            displayIcon?.let { raw ->
                val cleaned = raw.substringBefore(',').trim().trim('"')
                if (cleaned.endsWith(".exe", ignoreCase = true) && File(cleaned).isFile) {
                    return cleaned
                }
            }
            installDir?.let { dir ->
                for (exe in exeNames) {
                    val candidate = File(dir, exe)
                    if (candidate.isFile) return candidate.absolutePath
                }
            }
        }
        return null
    }

    private fun findMacAppBundle(bundleId: String): String? {
        val output = runProbe("mdfind", "kMDItemCFBundleIdentifier == '$bundleId'") ?: return null
        return output.lineSequence()
            .map { it.trim() }
            .firstOrNull { it.endsWith(".app") && File(it).isDirectory }
    }

    private fun isMacAppRegistered(appName: String): Boolean =
        runProbe("open", "-Ra", appName) != null

    private fun isFlatpakAppInstalled(appId: String): Boolean =
        runProbe("flatpak", "info", appId) != null

    private fun findExecutableInPath(bin: String, isWindows: Boolean): String? {
        val pathEnv = System.getenv("PATH").orEmpty()
        val ext = if (isWindows) ".exe" else ""
        for (dir in pathEnv.split(File.pathSeparatorChar)) {
            if (dir.isBlank()) continue
            val candidate = File(dir, "$bin$ext")
            if (candidate.isFile && candidate.canExecute()) return candidate.absolutePath
        }
        return null
    }

    private fun runProbe(vararg cmd: String): String? {
        return try {
            val proc = ProcessBuilder(*cmd)
                .redirectErrorStream(true)
                .start()
            val output = proc.inputStream.bufferedReader().use { it.readText() }
            if (!proc.waitFor(2, TimeUnit.SECONDS)) {
                proc.destroyForcibly()
                return null
            }
            if (proc.exitValue() == 0) output else null
        } catch (_: Exception) {
            null
        }
    }
}
