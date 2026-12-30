package top.phj233.magplay

import android.content.Intent
import android.content.res.Configuration
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import java.util.concurrent.Executors
import top.phj233.magplay.engine.TorrentBridge
import top.phj233.magplay.i18n.I18n
import top.phj233.magplay.ui.platform.DeepLinkBridge

class MainActivity : ComponentActivity() {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val networkExecutor = Executors.newSingleThreadExecutor()
    private var connectivityManager: ConnectivityManager? = null
    private var lastNetworkKey: String? = null
    private var hasStoppedOnce = false
    private val syncRunnable = Runnable {
        networkExecutor.execute {
            try {
                TorrentBridge.notifyNetworkChanged()
            } catch (_: Exception) {
                // 网络切换重同步失败不应影响主界面
            }
        }
    }
    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            val transport = when {
                networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "wifi"
                networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "cell"
                networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "eth"
                else -> "other"
            }
            val key = "${network.networkHandle}:$transport"
            if (lastNetworkKey != null && lastNetworkKey != key) {
                // 防抖 1.5s，避免弱网切换抖动反复触发重新汇报
                mainHandler.removeCallbacks(syncRunnable)
                mainHandler.postDelayed(syncRunnable, 1_500L)
            }
            lastNetworkKey = key
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIncomingIntent(intent)
        registerNetworkSync()
        enableEdgeToEdge()
        setContent {
            MagPlayApp()
        }
    }

    override fun onStart() {
        super.onStart()
        if (hasStoppedOnce) {
            // 锁屏/后台切回前台时，NAT 映射或 Wi-Fi 省电状态可能已变化，重开网络套接字并重新汇报
            hasStoppedOnce = false
            mainHandler.removeCallbacks(syncRunnable)
            mainHandler.postDelayed(syncRunnable, 500L)
        }
    }

    override fun onStop() {
        hasStoppedOnce = true
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val localeTag = newConfig.locales.get(0)?.toLanguageTag() ?: return
        I18n.apply(I18n.configuredLanguage.value, localeTag)
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(syncRunnable)
        connectivityManager?.let { cm ->
            try {
                cm.unregisterNetworkCallback(networkCallback)
            } catch (_: IllegalArgumentException) {
                // 回调未注册或已注销时忽略
            }
        }
        connectivityManager = null
        networkExecutor.shutdownNow()
        super.onDestroy()
    }

    private fun registerNetworkSync() {
        val cm = getSystemService(ConnectivityManager::class.java) ?: return
        try {
            cm.registerDefaultNetworkCallback(networkCallback)
            connectivityManager = cm
        } catch (_: SecurityException) {
            // 极端系统限制下忽略回调注册失败
        }
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            Intent.ACTION_VIEW -> {
                if (DeepLinkBridge.submit(intent.dataString)) {
                    // 消费后清空 data，避免 Activity 因系统原因重建时重复触发解析
                    intent.data = null
                }
            }
            Intent.ACTION_SEND -> {
                if (intent.type?.startsWith("text/") == true) {
                    val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
                        ?: intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString()
                    DeepLinkBridge.submit(sharedText, notifyIfInvalid = true)
                    intent.removeExtra(Intent.EXTRA_TEXT)
                }
            }
        }
    }
}
