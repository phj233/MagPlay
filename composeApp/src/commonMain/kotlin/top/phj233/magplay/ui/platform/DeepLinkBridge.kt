package top.phj233.magplay.ui.platform

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import top.phj233.magplay.util.MagnetUriParser

/**
 * 跨平台外部磁链深链分发中心，承载冷启动、热启动及系统分享传入的 magnet: 链接。
 */
object DeepLinkBridge {
    private val _pendingMagnet = MutableStateFlow<String?>(null)
    val pendingMagnet: StateFlow<String?> = _pendingMagnet.asStateFlow()

    private val _pendingNotice = MutableStateFlow<String?>(null)
    val pendingNotice: StateFlow<String?> = _pendingNotice.asStateFlow()

    /**
     * 提交外部传入的 URI 或纯文本分享内容；自动提取首个有效的 magnet: 链接。
     */
    fun submit(rawText: String?, notifyIfInvalid: Boolean = false): Boolean {
        val magnet = MagnetUriParser.extractFirstMagnetLink(rawText)
        if (magnet == null) {
            if (notifyIfInvalid) {
                _pendingNotice.value = "未在分享内容中检测到有效的磁力链接"
            }
            return false
        }
        _pendingMagnet.value = magnet
        return true
    }

    /**
     * 原子消费当前待处理的磁链，避免重组或重建页面时重复触发解析。
     */
    fun consume(): String? {
        val current = _pendingMagnet.value ?: return null
        _pendingMagnet.value = null
        return current
    }

    fun consumeNotice(): String? {
        val current = _pendingNotice.value ?: return null
        _pendingNotice.value = null
        return current
    }
}
