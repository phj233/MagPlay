package org.rustls.platformverifier

import android.content.Context
import android.net.http.X509TrustManagerExtensions
import java.io.ByteArrayInputStream
import java.security.KeyStore
import java.security.cert.CertificateEncodingException
import java.security.cert.CertificateExpiredException
import java.security.cert.CertificateFactory
import java.security.cert.CertificateNotYetValidException
import java.security.cert.X509Certificate
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509TrustManager

/**
 * 与 rustls-platform-verifier 0.7.1 JNI 协议对齐的校验结果对象。
 * code: 0=Ok, 1=Unavailable, 2=Expired, 3=UnknownCert, 4=Revoked, 5=InvalidEncoding, 6=InvalidExtension
 */
@Suppress("unused")
class VerificationResult(
    @JvmField val code: Int,
    @JvmField val message: String? = null,
)

/**
 * 基于 Android 系统原生 TrustManager 的证书校验桥接，供 librqbit 的 HTTPS Tracker 使用。
 */
@Suppress("unused")
object CertificateVerifier {
    private val trustManager: X509TrustManager? by lazy {
        runCatching {
            val tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
            tmf.init(null as KeyStore?)
            tmf.trustManagers.filterIsInstance<X509TrustManager>().firstOrNull()
        }.getOrNull()
    }

    @JvmStatic
    fun verifyCertificateChain(
        context: Context,
        serverName: String,
        authType: String,
        allowedEkus: Array<String>,
        ocspResponse: ByteArray?,
        now: Long,
        certChainBytes: Array<ByteArray>,
    ): VerificationResult {
        val tm = trustManager ?: return VerificationResult(1, "No Android X509TrustManager available")
        val factory = runCatching { CertificateFactory.getInstance("X.509") }
            .getOrElse { return VerificationResult(1, it.message) }

        val chain = try {
            certChainBytes.map { bytes ->
                factory.generateCertificate(ByteArrayInputStream(bytes)) as X509Certificate
            }.toTypedArray()
        } catch (e: Exception) {
            return VerificationResult(5, e.message ?: "Invalid X.509 certificate encoding")
        }

        if (chain.isEmpty()) {
            return VerificationResult(5, "Empty certificate chain")
        }

        return try {
            X509TrustManagerExtensions(tm).checkServerTrusted(chain, authType, serverName)
            VerificationResult(0)
        } catch (e: CertificateExpiredException) {
            VerificationResult(2, e.message)
        } catch (e: CertificateNotYetValidException) {
            VerificationResult(2, e.message)
        } catch (e: CertificateEncodingException) {
            VerificationResult(5, e.message)
        } catch (e: Exception) {
            VerificationResult(3, e.message ?: "Untrusted certificate chain")
        }
    }
}
