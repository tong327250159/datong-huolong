package com.datong.huolong.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** 证书指纹解析：sha256/<44 位 base64>，容忍空白与省略前缀 */
class CertPinTest {

    @Test
    fun blank_means_no_pin() {
        assertNull(CertPin.canonicalize(null))
        assertNull(CertPin.canonicalize(""))
        assertNull(CertPin.canonicalize("   \n "))
    }

    @Test
    fun accepts_full_and_bare_forms() {
        val body = "5ZjXdQAM5kMxC5c3MDFkb2FbjOhOhj6C3Xn/eHzK3Ks="
        val canonical = "sha256/$body"
        assertEquals(canonical, CertPin.canonicalize(canonical))
        assertEquals(canonical, CertPin.canonicalize(body))
        assertEquals(canonical, CertPin.canonicalize("  $canonical \n"))
        assertEquals(canonical, CertPin.canonicalize("SHA256/$body"))
        // 中间夹空白/换行也能救回来
        assertEquals(canonical, CertPin.canonicalize(body.chunked(12).joinToString("\n")))
    }

    @Test
    fun rejects_malformed_pin() {
        assertThrows(IllegalArgumentException::class.java) { CertPin.canonicalize("abc") }
        assertThrows(IllegalArgumentException::class.java) { CertPin.canonicalize("sha256/abc") }
        assertThrows(IllegalArgumentException::class.java) { CertPin.canonicalize("5ZjXdQAM5kMxC5c3MDFkb2FbjOhOhj6C3Xn/eHzK3Ks") } // 少了 '='
        assertThrows(IllegalArgumentException::class.java) { CertPin.canonicalize("sha256:5ZjXdQAM5kMxC5c3MDFkb2FbjOhOhj6C3Xn/eHzK3Ks=") }
        val msg = assertThrows(IllegalArgumentException::class.java) { CertPin.canonicalize("xyz") }.message
        assertTrue(msg!!.contains("证书指纹格式不对"))
    }
}