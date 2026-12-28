package com.datong.huolong.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.RandomAccessFile

/** 0.16.x 语音包回归：四套语音包 VoiceKeys.ALL（57 个）齐全、格式统一（24k 单声道 16bit PCM；0.16.1 dm/df 为 seed-audio 方言 TTS）、大同话台词去「哇」刷屏并落地抖音牌桌口语 */
class VoicePackAssetsTest {
    private val keys = VoiceKeys.ALL

    @Test
    fun allVariantsContainAllClips() {
        val root = File("src/main/assets/voice")
        assertTrue("voice assets missing: ${root.absolutePath}", root.isDirectory)
        for (variant in listOf("cm", "cf", "dm", "df")) {
            for (key in keys) {
                val f = File(root, "$variant/$key.wav")
                assertTrue("$variant/$key.wav missing", f.isFile)
                assertTrue("$variant/$key.wav too small: ${f.length()}", f.length() > 1500)
            }
        }
    }

    @Test
    fun wavFormatIs24kMonoPcm16() {
        val root = File("src/main/assets/voice")
        for (variant in listOf("cm", "cf", "dm", "df")) {
            for (key in keys) {
                val f = File(root, "$variant/$key.wav")
                RandomAccessFile(f, "r").use { raf ->
                    val head = ByteArray(44)
                    raf.readFully(head)
                    assertEquals("RIFF", String(head, 0, 4, Charsets.US_ASCII))
                    assertEquals("WAVE", String(head, 8, 4, Charsets.US_ASCII))
                    val channels = (head[22].toInt() and 0xFF) or ((head[23].toInt() and 0xFF) shl 8)
                    val rate = (head[24].toInt() and 0xFF) or
                        ((head[25].toInt() and 0xFF) shl 8) or
                        ((head[26].toInt() and 0xFF) shl 16) or
                        ((head[27].toInt() and 0xFF) shl 24)
                    val bits = (head[34].toInt() and 0xFF) or ((head[35].toInt() and 0xFF) shl 8)
                    assertEquals("$variant/$key channels", 1, channels)
                    assertEquals("$variant/$key sampleRate", 24000, rate)
                    assertEquals("$variant/$key bits", 16, bits)
                }
            }
        }
    }

    @Test
    fun datongLinesUseDouyinTableTalkWithoutShaanxiOrWaSpam() {
        val json = File("../../scripts/voice-lines.json").readText()
        val dLines = Regex("\"d\"\\s*:\\s*\"([^\"]+)\"").findAll(json).map { it.groupValues[1] }.toList()
        assertEquals(keys.size, dLines.size)
        for (line in dLines) {
            assertFalse("大同话台词别用陕西腔「咧」: $line", line.contains("咧"))
            assertFalse("大同话台词别用陕西腔「啥」: $line", line.contains("啥"))
            assertTrue("台词应短促上口（≤12 字）: $line", line.length <= 12)
        }
        // 0.16.0：去掉每条都拖「哇」的刷屏（上一版 57 条里 49 条带「哇」），只保留少数语气句
        val waCount = dLines.count { it.contains("哇") }
        assertTrue("大同话台词带「哇」的有 $waCount 条，应 ≤5 条", waCount <= 5)
        assertTrue("绝大多数台词应以感叹号收束", dLines.count { it.endsWith("！") } >= 50)
        // 抖音真人牌桌口语素材落地（报牌短句 + 剩牌提醒 + 赢局）
        assertTrue(dLines.contains("对二！"))
        assertTrue(dLines.contains("俩大王！"))
        assertTrue(dLines.contains("就剩一张啦！"))
        assertTrue(dLines.contains("杀啦！"))
        assertTrue(dLines.contains("溜啦！"))
        assertTrue(dLines.contains("咱赢啦，拿下了！"))
    }
}