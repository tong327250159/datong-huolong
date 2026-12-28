package com.datong.huolong.ui

import android.content.Context
import android.content.res.AssetFileDescriptor
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.speech.tts.TextToSpeech
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import java.util.Locale

/** 语音包键名（与 scripts/voice-lines.json、assets/voice/<variant>/<key>.wav 对应） */
object VoiceKeys {
    const val TURN = "turn"
    const val DECLARE = "declare"
    const val BURY = "bury"
    const val BURY_WAIT = "bury_wait"
    const val KOUWANG = "kouwang"
    const val PLAY_START = "play_start"
    const val WIN = "win"
    const val LOSE = "lose"
    const val LOW1 = "low1"
    const val LOW2 = "low2"
    const val KILL = "kill"
    const val LIU = "liu"
    const val FOLLOW = "follow"
    const val BJ = "bj"
    const val SJ = "sj"
    const val P2 = "p2"
    const val PBJ = "pbj"
    const val PSJ = "psj"

    /** 0.14.0 补齐单张 s*、对子 p*：每个点数都有播报，任何一张/一对出牌都有声 */
    val SINGLES = listOf("s3", "s4", "s5", "s6", "s7", "s8", "s9", "s10", "sjq", "sq", "sk", "sa", "s2")
    val PAIRS = listOf("p3", "p4", "p5", "p6", "p7", "p8", "p9", "p10", "pjq", "pq", "pk", "pa")

    val ALL = listOf(
        TURN, DECLARE, BURY, BURY_WAIT, KOUWANG, PLAY_START, WIN, LOSE, LOW1, LOW2,
        KILL, LIU, FOLLOW, BJ, SJ, P2, PBJ, PSJ,
        "tj", "t3", "t4", "t5", "t6", "t7", "t8", "t9", "t10", "tjq", "tq", "tk", "ta", "t2",
    ) + SINGLES + PAIRS

    val LANGS = listOf("mandarin" to "普通话", "datong" to "大同话")
    val GENDERS = listOf("male" to "男声", "female" to "女声")

    /** 四套内置语音包：c=普通话 d=大同话，m=男声 f=女声 */
    val VARIANTS = listOf("dm", "df", "cm", "cf")

    /** 语音包目录：c=普通话 d=大同话，m=男声 f=女声 */
    fun variant(lang: String, gender: String): String =
        (if (lang == "datong") "d" else "c") + (if (gender == "female") "f" else "m")

    /**
     * 0.18.0 同桌多声线：自己用设置里选的音色包，其余三家按座位轮流用另外三套音色，
     * 避免四个座位全由同一把嗓子播报（一人分饰四角的机器感）。
     * 同一座位在整局内音色固定；换自己的音色包时，其他三席的音色也随之轮换但互不重复。
     */
    fun seatVariant(myVariant: String, mySeat: Int, seat: Int): String {
        if (seat == mySeat) return myVariant
        val rel = ((seat - mySeat) % 4 + 4) % 4
        if (rel == 0) return myVariant
        val others = VARIANTS.filter { it != myVariant }
        if (others.isEmpty()) return myVariant
        return others[(rel - 1) % others.size]
    }

    fun label(lang: String, gender: String): String =
        (if (lang == "datong") "大同话" else "普通话") + "·" + (if (gender == "female") "女声" else "男声")
}

/**
 * 语音播报（0.9.0，0.16.x 情感/方言 TTS 过渡包）：
 * - 牌桌播报全部走内置人声语音包 assets/voice/<variant>/<key>.wav（普通话/大同话 × 男声/女声 4 套，
 *   0.16.1 起 24kHz 过渡包；大同话 dm/df 由 seed-audio 按晋语大包片大同口音提示词生成，台词按抖音真人牌桌口语重写），
 *   用 SoundPool 低延迟播放，新播报会打断上一条，避免堆叠；播报时自动压低 BGM（ducking）；
 * - 快捷语等任意文本仍走系统中文 TTS（同样压低 BGM），不可用时静默降级。
 */
class VoiceSpeaker(context: Context) {

    private val appContext = context.applicationContext
    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val unduckRunnable = Runnable { GameSound.duckBgm(false) }
    private val attrs = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()
    private val pool: SoundPool = SoundPool.Builder().setMaxStreams(2).setAudioAttributes(attrs).build()
    private var variant: String = ""
    private val idsByVariant = HashMap<String, HashMap<String, Int>>()
    private val durationMsByVariant = HashMap<String, HashMap<String, Long>>()
    private var lastStream = 0
    private val rng = java.util.Random()

    private var clipPlayer: MediaPlayer? = null

    private var tts: TextToSpeech? = null
    private var ready = false
    private var released = false
    private var pending: String? = null
    private var seq = 0

    init {
        runCatching {
            tts = TextToSpeech(context.applicationContext) { status ->
                if (released) return@TextToSpeech
                if (status == TextToSpeech.SUCCESS) {
                    val engine = tts ?: return@TextToSpeech
                    val result = runCatching { engine.setLanguage(Locale.CHINA) }
                        .getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
                    ready = result != TextToSpeech.LANG_MISSING_DATA && result != TextToSpeech.LANG_NOT_SUPPORTED
                    runCatching { engine.setSpeechRate(1.05f) }
                    pending?.let { text ->
                        pending = null
                        speakNow(text)
                    }
                }
            }
        }
    }

    /** 切换自己的语音包（cm/cf/dm/df）；已加载过的音色缓存保留，其余三席音色自动预加载 */
    fun setVariant(v: String) {
        if (released || v == variant) return
        variant = v
        runCatching { pool.stop(lastStream) }
        preload()
    }

    private fun preload() {
        // 先加载自己的音色，再补同桌其他三套（每套 57 条，共 228 条短音频，约 9MB 解码后内存）
        val order = listOf(variant) + VoiceKeys.VARIANTS.filter { it != variant }
        for (v in order) {
            if (v.isBlank()) continue
            for (key in VoiceKeys.ALL) load(v, key)
        }
    }

    private fun load(v: String, key: String): Int {
        val map = idsByVariant.getOrPut(v) { HashMap() }
        map[key]?.let { return it }
        val id = runCatching {
            appContext.assets.openFd("voice/$v/$key.wav").use { afd: AssetFileDescriptor ->
                val len = afd.length
                if (len > 44) {
                    val ms = ((len - 44) / 2.0 / 24000.0 * 1000.0).toLong()
                    durationMsByVariant.getOrPut(v) { HashMap() }[key] = ms
                }
                pool.load(afd, 1)
            }
        }.getOrDefault(0)
        if (id != 0) map[key] = id
        return id
    }

    /**
     * 播放语音包片段（0.18.0）：
     * @param variantOverride 指定音色包（同桌其他玩家用各自声线）；为空时用自己设置的主音色包。
     * 每次播放带 ±6% 的微随机语速/音量，避免同一句台词反复播时报出机械的「复制粘贴感」。
     * 播报期间自动压低 BGM，压低时长按片段实际时长计算。
     */
    fun play(key: String, variantOverride: String? = null) {
        if (released) return
        runCatching {
            val want = variantOverride ?: variant
            var useVariant = want
            var id = load(useVariant, key)
            if (id == 0 && useVariant != variant) {
                // 其他音色缺失时退回自己的音色包，避免某席静音
                useVariant = variant
                id = load(useVariant, key)
            }
            if (id != 0) {
                val clipMs = durationMsByVariant[useVariant]?.get(key) ?: 800L
                duckBgm((clipMs.coerceIn(450L, 3500L) + 260L))
                runCatching { pool.stop(lastStream) }
                val rate = 0.94f + rng.nextFloat() * 0.12f
                val vol = 0.92f + rng.nextFloat() * 0.08f
                lastStream = pool.play(id, vol, vol, 1, 0, rate)
            }
        }
    }

    /** 播报时把 BGM 压低 ms 毫秒，多段语音连播会顺延，避免背景音乐盖住人声 */
    private fun duckBgm(ms: Long) {
        runCatching {
            GameSound.duckBgm(true)
            mainHandler.removeCallbacks(unduckRunnable)
            mainHandler.postDelayed(unduckRunnable, ms)
        }
    }

    fun speak(text: String) {
        if (released || text.isBlank()) return
        if (!ready) {
            pending = text
            return
        }
        speakNow(text)
    }

    /** 播放资源里的长音频（保留给旧调用方） */
    fun playClip(rawResId: Int) {
        if (released) return
        runCatching {
            clipPlayer?.let { runCatching { it.stop() }; runCatching { it.release() } }
            val mp = MediaPlayer.create(appContext, rawResId) ?: return
            clipPlayer = mp
            mp.setOnCompletionListener {
                runCatching { it.release() }
                if (clipPlayer === it) clipPlayer = null
            }
            duckBgm(1800L)
            mp.start()
        }
    }

    private fun speakNow(text: String) {
        seq += 1
        duckBgm(1600L)
        runCatching { tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "huolong-$seq") }
    }

    fun shutdown() {
        released = true
        pending = null
        runCatching { mainHandler.removeCallbacks(unduckRunnable) }
        runCatching { GameSound.duckBgm(false) }
        runCatching { clipPlayer?.stop() }
        runCatching { clipPlayer?.release() }
        clipPlayer = null
        runCatching { pool.release() }
        runCatching { tts?.stop() }
        runCatching { tts?.shutdown() }
        tts = null
        ready = false
    }
}

/** 大同方言快捷语改写（只用于系统 TTS 念快捷语，牌桌播报走内置语音包；0.16.0 台词与 voice-lines.json 同步） */
fun dialectize(text: String): String = text
    .replace("轮到你出牌", "轮着你啦，快出哇！")
    .replace("请埋底六张牌", "埋底啦，撂六张！")
    .replace("庄家埋底中", "庄家正埋底嘞，等一阵哇")
    .replace("扣王摘星阶段", "扣王啦，有王快扣！")
    .replace("开始出牌", "开打啦，出牌哇！")
    .replace("我方胜", "咱赢啦，拿下了！")
    .replace("对方胜", "人家赢啦！")

@Composable
fun rememberVoiceSpeaker(): VoiceSpeaker {
    val ctx = LocalContext.current
    val speaker = remember { VoiceSpeaker(ctx) }
    DisposableEffect(speaker) {
        onDispose { speaker.shutdown() }
    }
    return speaker
}