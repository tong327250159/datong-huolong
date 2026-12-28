package com.datong.huolong.data

import android.content.Context

/**
 * 本地只存四样东西：服务器地址、证书指纹、昵称、session token。
 * 手牌一律不落盘（与服务端"手牌不落盘"对齐），退出进程就没了。
 */
class Prefs(context: Context) {

    private val sp = context.getSharedPreferences("huolong", Context.MODE_PRIVATE)

    var serverUrl: String
        get() = sp.getString(KEY_URL, DEFAULT_URL) ?: DEFAULT_URL
        set(value) = sp.edit().putString(KEY_URL, value).apply()

    /** 证书指纹（sha256/...，空 = 不做指纹固定；wss + 自签证书时必填） */
    var certPin: String
        get() = sp.getString(KEY_PIN, DEFAULT_PIN) ?: DEFAULT_PIN
        set(value) = sp.edit().putString(KEY_PIN, value).apply()

    var nickname: String
        get() = sp.getString(KEY_NICK, "") ?: ""
        set(value) = sp.edit().putString(KEY_NICK, value).apply()

    var token: String?
        get() = sp.getString(KEY_TOKEN, null)
        set(value) {
            if (value == null) sp.edit().remove(KEY_TOKEN).apply()
            else sp.edit().putString(KEY_TOKEN, value).apply()
        }

    /** 语音播报开关（默认开：轮到你出牌、发牌/埋底/结算/下一局关键节点播报） */
    var voiceEnabled: Boolean
        get() = sp.getBoolean(KEY_VOICE, true)
        set(value) = sp.edit().putBoolean(KEY_VOICE, value).apply()

    /** 背景音乐开关 */
    var musicEnabled: Boolean
        get() = sp.getBoolean(KEY_MUSIC, true)
        set(value) = sp.edit().putBoolean(KEY_MUSIC, value).apply()

    /** 游戏音效开关（轮到自己提示音/震动） */
    var sfxEnabled: Boolean
        get() = sp.getBoolean(KEY_SFX, true)
        set(value) = sp.edit().putBoolean(KEY_SFX, value).apply()

    /** 本地战绩：每行一条，最多保留 50 条；只存本机，不上传 */
    var matchRecords: String
        get() = sp.getString(KEY_RECORDS, "") ?: ""
        set(value) = sp.edit().putString(KEY_RECORDS, value).apply()

    /** 主题方案 id：wood=晋北牌室 / postcard=纸本明信片 / lamp=灯下牌局（0.24.0） */
    var themeId: String
        get() = sp.getString(KEY_THEME, "wood") ?: "wood"
        set(value) = sp.edit().putString(KEY_THEME, value).apply()

    /** 语音口音：mandarin=普通话 / datong=大同话（默认大同话，沿用旧版方言默认开） */
    var voiceLang: String
        get() = sp.getString(KEY_VOICE_LANG, "datong") ?: "datong"
        set(value) = sp.edit().putString(KEY_VOICE_LANG, value).apply()

    /** 播报音色：male=男声 / female=女声 */
    var voiceGender: String
        get() = sp.getString(KEY_VOICE_GENDER, "male") ?: "male"
        set(value) = sp.edit().putString(KEY_VOICE_GENDER, value).apply()

    /** 局内语音对话开关（按住说话；默认关，打开后牌桌显示麦克风、自动播放牌友语音） */
    var voiceChatEnabled: Boolean
        get() = sp.getBoolean(KEY_VOICE_CHAT, false)
        set(value) = sp.edit().putBoolean(KEY_VOICE_CHAT, value).apply()

    /** 0.24.0 实时连麦开关（4 人同时说话；默认关，打开后进房自动连麦） */
    var liveVoiceEnabled: Boolean
        get() = sp.getBoolean(KEY_LIVE_VOICE, false)
        set(value) = sp.edit().putBoolean(KEY_LIVE_VOICE, value).apply()

    /** 旧版「大同方言语音」开关：仅用于迁移到 voiceLang */
    val legacyDialectEnabled: Boolean
        get() = sp.getBoolean(KEY_DIALECT, true)

    companion object {
        private const val KEY_URL = "serverUrl"
        private const val KEY_PIN = "certPin"
        private const val KEY_NICK = "nickname"
        private const val KEY_TOKEN = "sessionToken"
        private const val KEY_VOICE = "voiceEnabled"
        private const val KEY_MUSIC = "musicEnabled"
        private const val KEY_SFX = "sfxEnabled"
        private const val KEY_DIALECT = "dialectEnabled"
        private const val KEY_VOICE_LANG = "voiceLang"
        private const val KEY_VOICE_GENDER = "voiceGender"
        private const val KEY_VOICE_CHAT = "voiceChatEnabled"
        private const val KEY_LIVE_VOICE = "liveVoiceEnabled"
        private const val KEY_RECORDS = "matchRecords"
        private const val KEY_THEME = "themeId"

        /** 默认直接指向阿里云（华北2 北京）生产服：IP:8080 + 自签证书公钥指纹 */
        const val DEFAULT_URL = "wss://123.57.244.99:8080"
        const val DEFAULT_PIN = "sha256/S8MvuAjgQ9PDVIshIgui590rxe49u3nDFDeu/iKJBzY="
    }
}