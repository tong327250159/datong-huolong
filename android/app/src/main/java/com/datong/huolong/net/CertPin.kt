package com.datong.huolong.net

import okio.ByteString.Companion.decodeBase64

/**
 * 证书指纹（公钥 SPKI 的 SHA-256）解析与规范化。
 *
 * 口径与服务器 scripts/gen-cert.sh 写入的 certs/pin.txt、以及 OkHttp CertificatePinner 一致：
 *   sha256/<base64( sha256( SubjectPublicKeyInfo DER ) )>
 * 用户可以把 "sha256/xxxx" 整串粘进来，也可以只粘 44 位 base64；空白/换行会被忽略。
 */
object CertPin {

    private const val PREFIX = "sha256/"

    /**
     * @return null = 没填（不启用指纹固定，走系统 CA 校验）
     *         非空 = 规范化后的 "sha256/<base64>"
     * @throws IllegalArgumentException 填了但不是合法的 sha256 SPKI 指纹
     */
    @Throws(IllegalArgumentException::class)
    fun canonicalize(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        val body = (if (trimmed.startsWith(PREFIX, ignoreCase = true)) trimmed.substring(PREFIX.length) else trimmed)
            .filterNot { it.isWhitespace() }
        val bytes = body.decodeBase64()
        if (body.length != 44 || bytes == null || bytes.size != 32) {
            throw IllegalArgumentException("证书指纹格式不对：应为 sha256/ 开头的 44 位 base64（见服务器 certs/pin.txt）")
        }
        return PREFIX + bytes.base64()
    }
}