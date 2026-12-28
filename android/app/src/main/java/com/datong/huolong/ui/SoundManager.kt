package com.datong.huolong.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import com.datong.huolong.R

/**
 * 牌桌音效与背景音乐（0.7.0）：
 * - 音效走 SoundPool（低延迟）：选牌 / 发牌 / 出牌 / 得分 / 胜利 / 失败，受「游戏音效」开关控制；
 * - 背景音乐走 MediaPlayer 循环播放内置 24s 古筝风拨弦 BGM，受「背景音乐」开关控制；
 * - 任何初始化/播放失败都静默降级，不影响打牌。
 * 资源全部是 scripts/gen-audio.py 合成的 WAV（不引入任何外部版权素材）。
 */
object GameSound {
    private var appContext: Context? = null
    private var pool: SoundPool? = null
    private val soundIds = HashMap<Int, Int>()
    private var bgm: MediaPlayer? = null
    private var bgmWanted = false
    private var bgmForeground = true
    private const val BGM_BASE_VOLUME = 0.55f
    private const val BGM_DUCK_VOLUME = 0.24f
    private var bgmDucked = false

    private val SFX_RES = listOf(
        R.raw.sfx_select,
        R.raw.sfx_deal,
        R.raw.sfx_play,
        R.raw.sfx_score,
        R.raw.sfx_win,
        R.raw.sfx_lose,
    )

    fun init(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        if (pool != null) return
        runCatching {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val p = SoundPool.Builder().setMaxStreams(6).setAudioAttributes(attrs).build()
            pool = p
            for (res in SFX_RES) {
                soundIds[res] = p.load(ctx, res, 1)
            }
        }
    }

    fun play(context: Context, resId: Int, volume: Float = 1f) {
        init(context)
        runCatching {
            val id = soundIds[resId] ?: return
            pool?.play(id, volume, volume, 1, 0, 1f)
        }
    }

    /** 0.16.0 语音播报时自动压低 BGM（ducking），播报结束后由 VoiceSpeaker 恢复 */
    fun duckBgm(on: Boolean) {
        bgmDucked = on
        val mp = bgm ?: return
        runCatching {
            val v = if (bgmDucked) BGM_DUCK_VOLUME else BGM_BASE_VOLUME
            mp.setVolume(v, v)
        }
    }

    /** 背景音乐总开关（大厅/房间/牌桌共用；连接成功后随「背景音乐」开关启停） */
    fun setBgmEnabled(context: Context, enabled: Boolean) {
        appContext = context.applicationContext
        bgmWanted = enabled
        if (enabled) startBgmIfNeeded() else stopBgm()
    }

    /** 前后台切换：退到后台暂停，回到前台继续（不重新从头播） */
    fun setForeground(foreground: Boolean) {
        bgmForeground = foreground
        val mp = bgm
        if (mp != null) {
            runCatching {
                if (foreground) {
                    if (bgmWanted && !mp.isPlaying) mp.start()
                } else if (mp.isPlaying) {
                    mp.pause()
                }
            }
        } else if (foreground && bgmWanted) {
            startBgmIfNeeded()
        }
    }

    private fun startBgmIfNeeded() {
        if (!bgmWanted || !bgmForeground) return
        val ctx = appContext ?: return
        val existing = bgm
        if (existing != null) {
            runCatching { if (!existing.isPlaying) existing.start() }
            return
        }
        runCatching {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
            val mp = MediaPlayer.create(ctx, R.raw.bgm_table, attrs, 0) ?: return
            mp.isLooping = true
            val initialVolume = if (bgmDucked) BGM_DUCK_VOLUME else BGM_BASE_VOLUME
            mp.setVolume(initialVolume, initialVolume)
            mp.start()
            bgm = mp
        }
    }

    private fun stopBgm() {
        val mp = bgm
        bgm = null
        if (mp != null) {
            runCatching { if (mp.isPlaying) mp.stop() }
            runCatching { mp.release() }
        }
    }
}