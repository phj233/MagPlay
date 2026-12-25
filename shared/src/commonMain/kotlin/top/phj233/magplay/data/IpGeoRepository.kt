package top.phj233.magplay.data

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import top.phj233.magplay.util.IpGeoUtils

@Serializable
private data class CountryIsResponse(
    val ip: String = "",
    val country: String = "",
)

/**
 * 节点 IP 归属国家/地区查询与内存缓存仓库，避免每秒轮询重复请求外部 GeoIP 接口。
 */
class IpGeoRepository(
    private val httpClient: HttpClient,
    private val json: Json,
) {
    private val mutex = Mutex()
    private val cache = mutableMapOf<String, String>()
    private val inFlight = mutableSetOf<String>()
    private val semaphore = Semaphore(MAX_CONCURRENT_REQUESTS)

    suspend fun cachedCode(address: String): String {
        val ip = IpGeoUtils.extractHostIp(address)
        if (ip.isEmpty()) return ""
        if (IpGeoUtils.isLocalOrPrivateIp(ip)) return "LAN"
        return mutex.withLock { cache[ip].orEmpty() }
    }

    /**
     * 批量并发查询尚未缓存的公网 IP，返回新增解析到的 (ip -> countryCode) 映射。
     */
    suspend fun resolveMissing(addresses: List<String>): Map<String, String> {
        val pendingIps = mutex.withLock {
            addresses
                .asSequence()
                .map(IpGeoUtils::extractHostIp)
                .filter { it.isNotEmpty() && !IpGeoUtils.isLocalOrPrivateIp(it) }
                .distinct()
                .filter { it !in cache && it !in inFlight }
                .toList()
                .also { inFlight.addAll(it) }
        }
        if (pendingIps.isEmpty()) return emptyMap()

        val resolved = mutableMapOf<String, String>()
        try {
            val results = coroutineScope {
                pendingIps.map { ip ->
                    async {
                        semaphore.withPermit {
                            ip to fetchCountryCode(ip)
                        }
                    }
                }.awaitAll()
            }
            for ((ip, code) in results) {
                resolved[ip] = code
            }
        } finally {
            mutex.withLock {
                inFlight.removeAll(pendingIps.toSet())
                resolved.forEach { (ip, code) ->
                    // 失败结果写入空串，避免每秒轮询对异常 IP 反复重试
                    cache[ip] = code
                }
            }
        }
        return resolved.filterValues { it.isNotEmpty() }
    }

    private suspend fun fetchCountryCode(ip: String): String =
        try {
            val response = httpClient.get("https://api.country.is/$ip")
            if (!response.status.isSuccess()) return ""
            json.decodeFromString<CountryIsResponse>(response.bodyAsText()).country.uppercase()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            ""
        }

    companion object {
        private const val MAX_CONCURRENT_REQUESTS = 6
    }
}
