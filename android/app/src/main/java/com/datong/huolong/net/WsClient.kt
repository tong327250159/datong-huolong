package com.datong.huolong.net

import okhttp3.CertificatePinner
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString.Companion.decodeBase64
import java.net.Socket
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLEngine
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLPeerUnverifiedException
import javax.net.ssl.TrustManager
import javax.net.ssl.X509ExtendedTrustManager

/**
 * 只负责「一条 WebSocket 的生命周期」，不含任何游戏语义：
 * - 连上去、收到文本就回调、断了就回调
 * - 断线重连、hello 重放、token 恢复全部由 GameStore 决定（策略集中在一处，好调试）
 * - OkHttp 自带 ping/pong 心跳，这里再加一层应用层 ping 兜底中间设备断连
 *
 * 传输加密（阶段 6）：
 * - 没填指纹：走 OkHttp 默认（系统 CA + 主机名校验），适合 ws:// 内网调试或将来换成正式 CA 证书
 * - 填了指纹（"sha256/<base64>"，公钥 SPKI 的 SHA-256）：只认这把公钥——
 *   1) 自定义 TrustManager 在握手阶段校验服务器叶子证书的公钥指纹，对不上直接 CertificateException；
 *   2) 同时挂 OkHttp CertificatePinner（同一指纹）作为第二道校验。
 *   服务器换证书 / 中间人 / 指纹填错 -> 握手被拒，onClosed 里给出明确提示。
 *   主机名校验照常生效（证书 SAN 里要有连接用的 IP 或域名，gen-cert.sh 会自动写）。
 */
class WsClient(private val listener: Listener) {

    interface Listener {
        fun onOpen()
        fun onText(text: String)

        /**
         * @param fatal true = 重试也不会好的失败（指纹不匹配、证书/地址不匹配、明文被禁、地址或指纹格式错），
         *              调用方应停下重连、把原因直接展示出来；false = 网络类失败，可以自动重连
         */
        fun onClosed(reason: String, fatal: Boolean)
    }

    private var socket: WebSocket? = null

    @Volatile
    private var closedByUs = false

    /** 按（地址 + 指纹）缓存 OkHttpClient：同一配置的重连复用连接池，换了指纹就重建 */
    @Volatile
    private var cachedKey: String = ""

    @Volatile
    private var cachedClient: OkHttpClient? = null

    /**
     * @param pin 规范化后的 "sha256/<base64>"；null 表示不做指纹固定
     */
    fun connect(url: String, pin: String? = null) {
        closedByUs = false
        socket?.cancel()
        socket = null

        val request = try {
            Request.Builder().url(url).build()
        } catch (e: IllegalArgumentException) {
            listener.onClosed("地址不合法：${e.message}", true)
            return
        }

        val client = try {
            clientFor(url, pin)
        } catch (e: Exception) {
            listener.onClosed("TLS 配置失败：${e.message}", true)
            return
        }

        socket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                listener.onOpen()
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                listener.onText(text)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (!closedByUs) listener.onClosed("连接已关闭（$code）", false)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (!closedByUs) {
                    val (text, fatal) = friendlyFailure(t)
                    listener.onClosed(text, fatal)
                }
            }
        })
    }

    /** 返回 false 表示当前没有可用连接（调用方据此提示「未连接」） */
    fun send(text: String): Boolean {
        val ws = socket ?: return false
        return ws.send(text)
    }

    fun close(code: Int = 1000, reason: String = "bye") {
        closedByUs = true
        socket?.close(code, reason)
        socket = null
    }

    private fun clientFor(url: String, pin: String?): OkHttpClient {
        val key = "${pin ?: ""}|$url"
        cachedClient?.let { if (cachedKey == key) return it }

        val builder = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .pingInterval(20, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false)

        if (pin != null) {
            val host = ("https://" + url.substringAfter("://")).toHttpUrl().host
            val trust = PinTrustManager(host, pin)
            val sslContext = SSLContext.getInstance("TLS")
            sslContext.init(null, arrayOf<TrustManager>(trust), SecureRandom())
            // 注意：这里不再给 OkHttpClient.Builder 挂 certificatePinner。
            // OkHttp 内置的 pinner 校验前要过 CertificateChainCleaner，而 cleaner 依赖
            // trustManager.acceptedIssuers 建信任根索引；我们的 TrustManager 不是 CA 列表
            // （信任的是「这一把公钥」），acceptedIssuers 为空会让内置校验把对端证书清成空链。
            // 所以改为在 PinTrustManager 握手校验里直接调用 OkHttp CertificatePinner.check(host, leaf)。
            builder.sslSocketFactory(sslContext.socketFactory, trust)
        }

        return builder.build().also {
            cachedClient = it
            cachedKey = key
        }
    }

    /**
     * 把 OkHttp 的英文异常翻成牌友能看懂的提示。
     * 返回 (提示, fatal)：TLS/指纹/地址类问题是确定性的，重试多少次都一样 → fatal=true；
     * 连不上、超时、断网等网络问题 → fatal=false，交给上层自动重连。
     */
    private fun friendlyFailure(t: Throwable): Pair<String, Boolean> {
        val raw = generateSequence(t as Throwable?) { it.cause }.mapNotNull { it.message }.joinToString(" | ")
            .ifBlank { t.message ?: "网络异常" }
        val lower = raw.lowercase()
        val pinFailure = PIN_MISMATCH_TEXT
        return when {
            raw.contains(pinFailure) || lower.contains("certificate pinning") -> pinFailure to true
            lower.contains("cleartext") ->
                "当前安装包不允许明文连接，请改用 wss:// 并填写证书指纹" to true
            lower.contains("hostname") && lower.contains("not verified") ->
                "证书与服务器地址不匹配：服务器证书的 SAN 里需要包含你填的 IP/域名" to true
            lower.contains("trust anchor") || lower.contains("self signed") || lower.contains("self-signed") ->
                "服务器证书不受信任：自签证书请在「证书指纹」栏填写服务器 certs/pin.txt 里的指纹" to true
            else -> raw to false
        }
    }

    /**
     * 指纹固定的 TrustManager：握手阶段就校验服务器叶子证书的公钥 SPKI SHA-256。
     * 只接受「公钥指纹等于预设值」的服务器证书 —— 相当于把自签证书钉死在这一把公钥上。
     * 校验用 OkHttp 的 [CertificatePinner]（`pinner.check(host, leaf)`），自己再算一遍是为了
     * 在任何不一致时都能抛出带中文原因的 CertificateException。
     */
    private class PinTrustManager(private val host: String, pin: String) : X509ExtendedTrustManager() {
        private val expected: ByteArray = pin.removePrefix(PIN_PREFIX).decodeBase64()?.toByteArray()
            ?: throw IllegalArgumentException("证书指纹不是合法 base64")
        private val pinner: CertificatePinner = CertificatePinner.Builder().add(host, pin).build()

        override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) = rejectClient()
        override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String, socket: Socket?) = rejectClient()
        override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String, engine: SSLEngine?) = rejectClient()

        private fun rejectClient(): Nothing = throw CertificateException("client certificates not supported")

        override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) = verifyPin(chain)
        override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String, socket: Socket?) = verifyPin(chain)
        override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String, engine: SSLEngine?) = verifyPin(chain)

        private fun verifyPin(chain: Array<X509Certificate>) {
            val leaf = chain.firstOrNull() ?: throw CertificateException(PIN_MISMATCH_TEXT)
            val actual = MessageDigest.getInstance("SHA-256").digest(leaf.publicKey.encoded)
            if (!MessageDigest.isEqual(actual, expected)) throw CertificateException(PIN_MISMATCH_TEXT)
            try {
                // OkHttp CertificatePinner 再校验一次（与我们算的同一个 sha256/<base64> 口径）
                pinner.check(host, leaf)
            } catch (e: SSLPeerUnverifiedException) {
                throw CertificateException(PIN_MISMATCH_TEXT)
            }
        }

        override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
    }

    companion object {
        private const val PIN_PREFIX = "sha256/"
        private const val PIN_MISMATCH_TEXT = "证书指纹不匹配，已拒绝连接（服务器换了证书或指纹填错）"
    }
}