package com.datong.huolong.net

import okhttp3.WebSocketListener
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.KeyFactory
import java.security.KeyStore
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Base64
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocketFactory

/**
 * wss 指纹固定（TrustManager 校验 SPKI 指纹 + OkHttp CertificatePinner）的真实握手测试：
 * 本地起一个 HTTPS + WebSocket 的 MockWebServer（自签证书 A / B 两套），用 WsClient 去连。
 * - 指纹对上：握手成功，onOpen
 * - 服务器换成另一张证书（换证书）/ 指纹填错：onClosed「证书指纹不匹配」
 * - 没填指纹 + 自签证书：被系统信任链拦下
 * - 证书 SAN 与连接地址不符：被主机名校验拦下（指纹只固定公钥，主机名照常校验）
 */
class TlsPinTest {

    private val servers = mutableListOf<MockWebServer>()

    @After
    fun tearDown() {
        servers.forEach { runCatching { it.shutdown() } }
        servers.clear()
    }

    private fun startServer(certPem: String, keyPem: String): MockWebServer {
        val server = MockWebServer()
        server.useHttps(serverSocketFactory(certPem, keyPem), false)
        server.enqueue(MockResponse().withWebSocketUpgrade(object : WebSocketListener() {}))
        server.start()
        servers += server
        return server
    }

    private class Probe : WsClient.Listener {
        val latch = CountDownLatch(1)
        @Volatile var opened = false
        val closedReason = AtomicReference<String?>()
        @Volatile var closedFatal = false
        override fun onOpen() {
            opened = true
            latch.countDown()
        }
        override fun onText(text: String) = Unit
        override fun onClosed(reason: String, fatal: Boolean) {
            closedReason.set(reason)
            closedFatal = fatal
            latch.countDown()
        }
    }

    private fun attempt(url: String, pin: String?): Probe {
        val probe = Probe()
        val client = WsClient(probe)
        client.connect(url, pin)
        assertTrue("等待握手结果超时（$url）", probe.latch.await(10, TimeUnit.SECONDS))
        client.close()
        return probe
    }

    @Test
    fun correctPin_opens() {
        val server = startServer(CERT_A, KEY_A)
        val probe = attempt("wss://127.0.0.1:${server.port}", PIN_A)
        assertTrue("指纹对上应握手成功，实际：${probe.closedReason.get()}", probe.opened)
    }

    @Test
    fun swappedCertificate_samePin_isRejected() {
        // 服务器换成了另一张证书（B），客户端还拿着旧指纹 PIN_A -> 必须拒绝
        val server = startServer(CERT_B, KEY_B)
        val probe = attempt("wss://127.0.0.1:${server.port}", PIN_A)
        assertFalse(probe.opened)
        val reason = probe.closedReason.get()
        assertNotNull(reason)
        assertTrue("应提示证书指纹不匹配，实际：$reason", reason!!.contains("证书指纹不匹配"))
        assertTrue("指纹不匹配应标记为 fatal（不再自动重连）", probe.closedFatal)
    }

    @Test
    fun wrongPin_isRejected() {
        val server = startServer(CERT_A, KEY_A)
        val probe = attempt("wss://127.0.0.1:${server.port}", PIN_B)
        assertFalse(probe.opened)
        assertTrue(probe.closedReason.get().orEmpty().contains("证书指纹不匹配"))
        assertTrue(probe.closedFatal)
    }

    @Test
    fun userClosedNoSocket_refused_isRetryableNotFatal() {
        // 网络类失败（端口没人监听）不能标记成 fatal，否则断线重连就停了
        val port = java.net.ServerSocket(0).use { it.localPort }
        val probe = attempt("wss://127.0.0.1:$port", PIN_A)
        assertFalse(probe.opened)
        assertNotNull(probe.closedReason.get())
        assertFalse("连接被拒应可自动重连，实际提示：${probe.closedReason.get()}", probe.closedFatal)
    }

    @Test
    fun noPin_selfSigned_isRejectedBySystemTrust() {
        val server = startServer(CERT_A, KEY_A)
        val probe = attempt("wss://127.0.0.1:${server.port}", null)
        assertFalse(probe.opened)
        assertNotNull(probe.closedReason.get())
    }

    @Test
    fun correctPin_wrongHostname_isRejected() {
        // 证书 A 的 SAN 只有 IP:127.0.0.1；改用 localhost 连接 -> 主机名校验失败
        val server = startServer(CERT_A, KEY_A)
        val probe = attempt("wss://localhost:${server.port}", PIN_A)
        assertFalse(probe.opened)
        val reason = probe.closedReason.get()
        assertNotNull(reason)
        assertTrue("应提示证书与地址不匹配，实际：$reason", reason!!.contains("证书与服务器地址不匹配"))
        assertTrue("证书与地址不匹配应标记为 fatal", probe.closedFatal)
    }

    @Test
    fun fixturePins_matchCertificates() {
        // 防止 fixture 与 pin 常量不同步：从证书现算 SPKI sha256 再比对
        assertEquals(PIN_A, pinOf(CERT_A))
        assertEquals(PIN_B, pinOf(CERT_B))
    }

    companion object {
        // 测试专用自签证书（ECDSA P-256，SAN=IP:127.0.0.1，有效期到 2036，和线上无关）
        private const val CERT_A = """-----BEGIN CERTIFICATE-----
MIIBbjCCARSgAwIBAgIIftPpP/iy70IwCgYIKoZIzj0EAwIwGTEXMBUGA1UEAwwO
ZGF0b25nLWh1b2xvbmcwHhcNMjYxMjE1MDEzMDE5WhcNMzYxMjEzMDEzMDE5WjAZ
MRcwFQYDVQQDDA5kYXRvbmctaHVvbG9uZzBZMBMGByqGSM49AgEGCCqGSM49AwEH
A0IABN8iZl8F4vlxZtFdnNpEsVq2JFiVVrrUiopJUfsIDbn97ZcZZvQvAYxbAlNM
6r0wic6Zzs2kTw1baOhyj83R+aqjRjBEMAwGA1UdEwEB/wQCMAAwDgYDVR0PAQH/
BAQDAgeAMBMGA1UdJQQMMAoGCCsGAQUFBwMBMA8GA1UdEQQIMAaHBH8AAAEwCgYI
KoZIzj0EAwIDSAAwRQIgTuBTXLsP+vCWbQp0srfU+/VYeeHvw3WyYzSDdo/hQYQC
IQDdax2rsji8hCEEPosOfGpgjm5dO8cP/j5VQV1IGh/XBw==
-----END CERTIFICATE-----"""

        private const val KEY_A = """-----BEGIN PRIVATE KEY-----
MIGHAgEAMBMGByqGSM49AgEGCCqGSM49AwEHBG0wawIBAQQgqdsy56gzupaYPb5u
T+eGzLUwe7ezdR37buJijkz/TsyhRANCAATfImZfBeL5cWbRXZzaRLFatiRYlVa6
1IqKSVH7CA25/e2XGWb0LwGMWwJTTOq9MInOmc7NpE8NW2joco/N0fmq
-----END PRIVATE KEY-----"""

        private const val CERT_B = """-----BEGIN CERTIFICATE-----
MIIBbzCCARSgAwIBAgIIA99d5CpJcjgwCgYIKoZIzj0EAwIwGTEXMBUGA1UEAwwO
ZGF0b25nLWh1b2xvbmcwHhcNMjYxMjE1MDEzMDE5WhcNMzYxMjEzMDEzMDE5WjAZ
MRcwFQYDVQQDDA5kYXRvbmctaHVvbG9uZzBZMBMGByqGSM49AgEGCCqGSM49AwEH
A0IABKzkEHyV7BWBd1CgZnZwgfeoR6jBDqbDZtCzqjOK3QsQuh70/qL7BINZwiNW
eI/AdKnkX5qRh++oUmghsoS7ItWjRjBEMAwGA1UdEwEB/wQCMAAwDgYDVR0PAQH/
BAQDAgeAMBMGA1UdJQQMMAoGCCsGAQUFBwMBMA8GA1UdEQQIMAaHBH8AAAEwCgYI
KoZIzj0EAwIDSQAwRgIhAJ1SRIfZZk6uXC+HaB3StKUsOHOdLaw8Ui/4SihRnah/
AiEA/mnwIOJEzVFk6QxK2OwFaVg3pmFbbDqO2+2Eyao8Akc=
-----END CERTIFICATE-----"""

        private const val KEY_B = """-----BEGIN PRIVATE KEY-----
MIGHAgEAMBMGByqGSM49AgEGCCqGSM49AwEHBG0wawIBAQQgE1gGjCyWlkmowRqQ
9gEIUIWCWxEPtvx+Huc5IAT3tjihRANCAASs5BB8lewVgXdQoGZ2cIH3qEeowQ6m
w2bQs6ozit0LELoe9P6i+wSDWcIjVniPwHSp5F+akYfvqFJoIbKEuyLV
-----END PRIVATE KEY-----"""

        private const val PIN_A = "sha256/5ZjXdQAM5kMxC5c3MDFkb2FbjOhOhj6C3Xn/eHzK3Ks="
        private const val PIN_B = "sha256/vRrtl43RTjQNQvoo1rc//46q8VV4Nln08iOmj2f8iY4="

        private fun pemBytes(pem: String): ByteArray =
            Base64.getDecoder().decode(pem.lines().filter { !it.startsWith("-----") }.joinToString(""))

        private fun pinOf(certPem: String): String {
            val cert = CertificateFactory.getInstance("X.509")
                .generateCertificate(certPem.byteInputStream()) as X509Certificate
            val digest = java.security.MessageDigest.getInstance("SHA-256").digest(cert.publicKey.encoded)
            return "sha256/" + Base64.getEncoder().encodeToString(digest)
        }

        private fun serverSocketFactory(certPem: String, keyPem: String): SSLSocketFactory {
            val cert = CertificateFactory.getInstance("X.509")
                .generateCertificate(certPem.byteInputStream()) as X509Certificate
            val key = KeyFactory.getInstance("EC").generatePrivate(PKCS8EncodedKeySpec(pemBytes(keyPem)))
            val keyStore = KeyStore.getInstance("PKCS12")
            keyStore.load(null, null)
            keyStore.setKeyEntry("server", key, CharArray(0), arrayOf(cert))
            val kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm())
            kmf.init(keyStore, CharArray(0))
            val ctx = SSLContext.getInstance("TLS")
            ctx.init(kmf.keyManagers, null, null)
            return ctx.socketFactory
        }
    }
}