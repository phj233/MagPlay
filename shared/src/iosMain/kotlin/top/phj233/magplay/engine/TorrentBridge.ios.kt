@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package top.phj233.magplay.engine

import kotlinx.cinterop.toKString
import top.phj233.magplay.native.libtorrent.magplay_diagnose_network
import top.phj233.magplay.native.libtorrent.magplay_engine_port
import top.phj233.magplay.native.libtorrent.magplay_engine_start
import top.phj233.magplay.native.libtorrent.magplay_engine_stop
import top.phj233.magplay.native.libtorrent.magplay_engine_update_limits
import top.phj233.magplay.native.libtorrent.magplay_free_string
import top.phj233.magplay.native.libtorrent.magplay_notify_network_changed
import top.phj233.magplay.native.libtorrent.magplay_probe_trackers
import top.phj233.magplay.native.libtorrent.magplay_reannounce

actual object TorrentBridge {
    actual fun start(downloadDir: String, trackersJson: String, configJson: String): String {
        val ptr = magplay_engine_start(downloadDir, trackersJson, configJson)
            ?: error("magplay_engine_start returned null")
        return try {
            ptr.toKString()
        } finally {
            magplay_free_string(ptr)
        }
    }

    actual fun updateLimits(limitsJson: String) {
        magplay_engine_update_limits(limitsJson)
    }

    actual fun stop() {
        magplay_engine_stop()
    }

    actual fun port(): Int = magplay_engine_port().toInt()

    actual fun probeTrackers(requestJson: String): String {
        val ptr = magplay_probe_trackers(requestJson) ?: error("magplay_probe_trackers returned null")
        return try {
            ptr.toKString()
        } finally {
            magplay_free_string(ptr)
        }
    }

    actual fun reannounce(requestJson: String): String {
        val ptr = magplay_reannounce(requestJson) ?: error("magplay_reannounce returned null")
        return try {
            ptr.toKString()
        } finally {
            magplay_free_string(ptr)
        }
    }

    actual fun notifyNetworkChanged() {
        magplay_notify_network_changed()
    }

    actual fun diagnoseNetwork(): String {
        val ptr = magplay_diagnose_network() ?: error("magplay_diagnose_network returned null")
        return try {
            ptr.toKString()
        } finally {
            magplay_free_string(ptr)
        }
    }
}
