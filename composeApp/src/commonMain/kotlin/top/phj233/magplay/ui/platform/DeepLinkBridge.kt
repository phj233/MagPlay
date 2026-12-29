package top.phj233.magplay.ui.platform

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.jetbrains.compose.resources.StringResource
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.deep_link_invalid_notice
import top.phj233.magplay.util.MagnetUriParser

/**
 * 跨平台外部磁链深链分发中心，承载冷启动、热启动及系统分享传入的 magnet: 链接。
 */
object DeepLinkBridge {
    private val _pendingMagnet = MutableStateFlow<String?>(null)
    val pendingMagnet: StateFlow<String?> = _pendingMagnet.asStateFlow()

    private val _pendingNoticeRes = MutableStateFlow<StringResource?>(null)
    val pendingNoticeRes: StateFlow<StringResource?> = _pendingNoticeRes.asStateFlow()

    /**
     * 提交外部传入的 URI 或纯文本分享内容；自动提取首个有效的 magnet: 链接。
     */
    fun submit(rawText: String?, notifyIfInvalid: Boolean = false): Boolean {
        val magnet = MagnetUriParser.extractFirstMagnetLink(rawText)
        if (magnet == null) {
            if (notifyIfInvalid) {
                _pendingNoticeRes.value = Res.string.deep_link_invalid_notice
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

    fun consumeNotice(): StringResource? {
        val current = _pendingNoticeRes.value ?: return null
        _pendingNoticeRes.value = null
        return current
    }
}
