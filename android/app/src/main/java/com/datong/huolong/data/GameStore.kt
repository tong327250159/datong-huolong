package com.datong.huolong.data

import android.content.Context
import com.datong.huolong.net.CLIENT_VERSION
import com.datong.huolong.net.PROTOCOL_VERSION
import com.datong.huolong.net.T
import com.datong.huolong.net.CertPin
import com.datong.huolong.net.WsClient
import com.datong.huolong.net.arrayOrEmpty
import com.datong.huolong.net.encodeFrame
import com.datong.huolong.net.intList
import com.datong.huolong.net.intOrNull
import com.datong.huolong.net.longOrNull
import com.datong.huolong.net.strList
import com.datong.huolong.net.strOrNull
import com.datong.huolong.ui.LiveVoiceEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale

/** 连接状态：IDLE 未连 / CONNECTING 首次连 / OPEN 已连 / RETRYING 断线重连中 / FAILED 放弃 */
enum class LinkState { IDLE, CONNECTING, OPEN, RETRYING, FAILED }

data class LogLine(val time: String, val text: String, val kind: Kind = Kind.INFO) {
    enum class Kind { INFO, GOOD, BAD }
}

data class TurnInfo(
    val seat: Int,
    val deadline: Long?,
    val trickIndex: Int,
    /** 本墩首家花色：'TRUMP' / 'S' / 'H' / 'D' / 'C'；本墩还没人出牌时为 null */
    val leadSuit: String? = null,
    val leadCount: Int? = null,
    val leadType: String? = null,
)

data class TrickPlay(val seat: Int, val cards: List<Card>, val auto: Boolean)

data class Notice(val code: String, val message: String)

/** 局内快捷语广播（用于牌桌气泡 + 语音播报） */
data class ChatEvent(val id: Long, val seat: Int, val nick: String, val text: String)

/** 局内语音消息（按住说话，松开发送；仅转发不落库） */
data class VoiceEvent(
    val id: Long,
    val seat: Int,
    val nick: String,
    val mime: String,
    val data: String,
    val durationMs: Int,
)

data class UiState(
    val link: LinkState = LinkState.IDLE,
    val linkHint: String = "",
    val serverUrl: String = "",
    /** 证书指纹（"sha256/..." 规范形式；空串 = 不固定指纹） */
    val certPin: String = "",
    val nickname: String = "",
    val playerId: String? = null,
    val token: String? = null,
    val mySeat: Int = 0,
    val room: RoomState? = null,
    /** 本次进房使用的房间密码（仅内存，离开即清空；用于生成邀请文本，不落盘） */
    val roomPassword: String = "",
    /** 语音播报开关（持久化在 Prefs） */
    val voiceEnabled: Boolean = true,
    val musicEnabled: Boolean = true,
    val sfxEnabled: Boolean = true,
    /** 语音口音：mandarin / datong */
    val voiceLang: String = "datong",
    /** 播报音色：male / female */
    val voiceGender: String = "male",
    /** 局内语音对话开关（按住说话、松开发送、自动播放；默认关，设置/菜单可开） */
    val voiceChatEnabled: Boolean = false,
    /** 0.24.0 四人实时连麦开关（持久化）与本地静音（仅本会话） */
    val liveVoiceEnabled: Boolean = false,
    val liveMuted: Boolean = false,
    /** 0.24.0 自由联机：10 张公共牌桌实时列表 */
    val publicRooms: List<PublicRoomInfo> = emptyList(),
    /** 本地战绩（最新在前，最多 50 条） */
    val records: List<String> = emptyList(),
    /** 主题 id：wood（晋北牌室·木案手作）/ postcard（大同古城·纸本明信片）/ lamp（灯下牌局·高对比大字） */
    val themeId: String = "wood",
    /** 当前本墩最大牌所在座位（服务端 game.played.currentLeaderSeat），用于「大」角标 */
    val leaderSeat: Int? = null,
    /** 只有我自己的手牌；服务端按座位单播，别人的牌永远拿不到 */
    val hand: List<Card> = emptyList(),
    val turn: TurnInfo? = null,
    val trick: List<TrickPlay> = emptyList(),
    /** 本局已经打出的全部牌（四家公开出牌，按出牌先后；记牌器用，重连由 game.sync.playedCards 补齐） */
    val playedCards: List<Card> = emptyList(),
    /** 四家实时手牌数（来自 room.state / game.dealt / game.played / game.turn / game.sync） */
    val handCounts: List<Int> = listOf(0, 0, 0, 0),
    val xianPoints: Int = 0,
    val dealerPoints: Int = 0,
    /** 底牌里的大王个数（room.state / game.buried / game.zhaixingResult / game.sync 都会刷新） */
    val bottomJokers: Int = 0,
    /** 有人摘星后公开的底牌（未公开时为空） */
    val bottomRevealed: Boolean = false,
    val bottomCards: List<Card> = emptyList(),
    /** 四家各自累计抓分（按座位） */
    val seatPoints: List<Int> = listOf(0, 0, 0, 0),
    /** 上一墩四家的出牌（用于「上轮」复盘） */
    val lastTrickPlays: List<TrickPlay> = emptyList(),
    /** 亮主 / 扣王窗口截止时间（来自帧里的 deadline）；埋底用进入 BURY 时的本地时间 +30s 仅作展示 */
    val windowDeadline: Long? = null,
    /** 服务端最近一次亮主/反主用的大王张数（0 = 还没人亮） */
    val declaredCount: Int = 0,
    val declaredSeat: Int? = null,
    /** 本次扣王窗口我是否已表态（扣了或不扣） */
    val zhaixingSubmitted: Boolean = false,
    /** 本次扣王窗口已提交「扣王」的人数（不扣王不广播，所以只作参考） */
    val zhaixingSubmittedCount: Int = 0,
    /** 本局结算（SETTLING 期间及结束后展示，下一局开始时清空） */
    val settlement: Settlement? = null,
    /** 最近一墩的结果（表盘中央提示谁拿下、几分） */
    val lastTrick: TrickResult? = null,
    /** 有上行动作在途（防连点）：值是上行帧类型，收到下一帧/报错/超时后清空 */
    val pending: String? = null,
    val log: List<LogLine> = emptyList(),
    val notice: Notice? = null,
    /** 最近一条局内快捷语（牌桌气泡 + 语音播报用） */
    val lastChat: ChatEvent? = null,
    /** 最近一条局内语音（开启局内语音时自动播放） */
    val lastVoice: VoiceEvent? = null,
    val busy: Boolean = false,
    /** 0.16.0 服务端时钟 - 本机时钟（毫秒），用于结算页倒计时按服务端 deadline 计算 */
    val serverClockOffsetMs: Long = 0,
)

/**
 * 全局唯一的连接 + 状态仓库。UI 只订阅 [state]，所有动作都通过这里的方法发出。
 *
 * 三条硬规则：
 * 1. 客户端不判断牌能不能出、谁大谁小——只发意图，等 `game.played` / `error`。
 * 2. 手牌只来自 `game.dealt`，出牌按 `game.played` 从本地镜像里扣，不自行推测。
 * 3. 断线后自动化重连并带 token 走 hello，服务端回补 `room.state` + `game.dealt(sync)`。
 */
class GameStore(context: Context) : WsClient.Listener {

    private val prefs = Prefs(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(
        UiState(
            serverUrl = prefs.serverUrl,
            certPin = prefs.certPin,
            nickname = prefs.nickname,
            token = prefs.token,
            voiceEnabled = prefs.voiceEnabled,
            musicEnabled = prefs.musicEnabled,
            sfxEnabled = prefs.sfxEnabled,
            voiceLang = if (prefs.legacyDialectEnabled) prefs.voiceLang else "mandarin",
            voiceGender = prefs.voiceGender,
            voiceChatEnabled = prefs.voiceChatEnabled,
            liveVoiceEnabled = prefs.liveVoiceEnabled,
            records = prefs.matchRecords.split("\n").filter { it.isNotBlank() },
            themeId = normalizeThemeId(prefs.themeId),
        ),
    )
    val state: StateFlow<UiState> = _state

    private val ws = WsClient(this)
    /** 0.24.0 实时连麦引擎（应用级单例，切换页面/对局阶段不断麦） */
    private val liveEngine = LiveVoiceEngine(context) { pcm -> sendLiveFrame(pcm) }
    private var liveVoiceJoined = false
    private var helloSentWithToken = false
    private var helloRetriedWithoutToken = false
    private var seq = 0L
    private var wantConnection = false
    private var pendingRoomPassword: String = ""
    private var reconnectAttempt = 0
    private var reconnectJob: Job? = null
    private var pendingJob: Job? = null
    private var connectWatchJob: Job? = null

    init {
        startPingLoop()
    }

    // ------------------------------------------------------------------ 对外命令

    /**
     * @param rawPin 证书指纹（可填 "sha256/..." 整串或 44 位 base64；留空 = 不固定指纹，走系统 CA 校验）
     */
    fun connect(rawUrl: String, nickname: String, rawPin: String = "") {
        val url = normalizeUrl(rawUrl)
        if (url.isEmpty()) {
            notice("提示", "请填写服务器地址，例如 wss://1.2.3.4:8443")
            return
        }
        val host = url.substringAfter("://").substringBefore("/").substringBefore(":")
        if (host.isBlank()) {
            notice("提示", "地址格式不对，应形如 wss://1.2.3.4:8443")
            return
        }
        val pin = try {
            CertPin.canonicalize(rawPin)
        } catch (e: IllegalArgumentException) {
            notice("提示", e.message ?: "证书指纹格式不对")
            return
        }
        val nick = nickname.trim()
        if (nick.isEmpty()) {
            notice("提示", "请填写昵称")
            return
        }
        // 0.24.0 登录修复：切换了服务器地址/证书指纹时旧 token 已无意义，先清掉；
        // 同一服务器但 token 过期时，下面 onError(ERR_SESSION) 会自动清 token 重发 hello。
        val prevUrl = normalizeUrl(prefs.serverUrl)
        val prevPin = prefs.certPin
        if (prevUrl != url || prevPin != (pin ?: "")) {
            prefs.token = null
            _state.update { it.copy(token = null) }
        }
        helloSentWithToken = false
        helloRetriedWithoutToken = false
        stopLiveAudio(sendLeave = true)
        prefs.serverUrl = rawUrl.trim()
        prefs.certPin = pin ?: ""
        prefs.nickname = nick
        wantConnection = true
        reconnectAttempt = 0
        _state.update {
            it.copy(
                serverUrl = rawUrl.trim(),
                certPin = pin ?: "",
                nickname = nick,
                notice = null,
                room = null,
                publicRooms = emptyList(),
                roomPassword = "",
                hand = emptyList(),
                turn = null,
                trick = emptyList(),
                playedCards = emptyList(),
                handCounts = List(4) { 0 },
                windowDeadline = null,
                declaredCount = 0,
                declaredSeat = null,
                zhaixingSubmitted = false,
                zhaixingSubmittedCount = 0,
                settlement = null,
                lastTrick = null,
                lastTrickPlays = emptyList(),
                bottomRevealed = false,
                bottomCards = emptyList(),
                seatPoints = List(4) { 0 },
                pending = null,
            )
        }
        connectWatchJob?.cancel()
        connectWatchJob = scope.launch {
            delay(11_000)
            if (wantConnection && _state.value.link != LinkState.OPEN) {
                wantConnection = false
                reconnectJob?.cancel()
                ws.close()
                val msg = "连接超时（11 秒）：请检查服务器地址与 8080 端口是否放行，或点「填入测试服」"
                _state.update {
                    it.copy(link = LinkState.FAILED, linkHint = msg, busy = false, notice = Notice("连不上服务器", msg))
                }
            }
        }
        open(url)
    }

    /** 取消正在进行的连接/重连，回到可编辑的连接页 */
    fun cancelConnect() {
        wantConnection = false
        connectWatchJob?.cancel()
        reconnectJob?.cancel()
        reconnectAttempt = 0
        stopLiveAudio(sendLeave = true)
        ws.close()
        _state.update {
            it.copy(link = LinkState.IDLE, linkHint = "已取消连接", busy = false, pending = null)
        }
    }

    fun disconnect() {
        wantConnection = false
        connectWatchJob?.cancel()
        reconnectJob?.cancel()
        reconnectAttempt = 0
        stopLiveAudio(sendLeave = true)
        ws.close()
        _state.update {
            it.copy(link = LinkState.IDLE, linkHint = "已断开", publicRooms = emptyList()).withoutRound()
        }
    }

    fun createRoom(password: String) {
        val pwd = password.trim()
        if (pwd.length < 4) {
            notice("提示", "房间密码至少 4 位")
            return
        }
        val data = JSONObject()
        data.put("nickname", _state.value.nickname)
        data.put("password", pwd)
        pendingRoomPassword = pwd
        send(T.ROOM_CREATE, data)
        _state.update { it.copy(busy = true, notice = null) }
    }

    fun joinRoom(code: String, password: String) {
        val roomCode = code.trim().uppercase(Locale.US)
        if (roomCode.length < 4) {
            notice("提示", "房间码至少 4 位")
            return
        }
        val data = JSONObject()
        data.put("roomCode", roomCode)
        data.put("password", password)
        data.put("nickname", _state.value.nickname)
        pendingRoomPassword = password.trim()
        send(T.ROOM_JOIN, data)
        _state.update { it.copy(busy = true, notice = null) }
    }

    /** 0.24.0 自由联机：刷新 10 张公共牌桌列表（大厅每 3 秒轮询一次） */
    fun refreshPublicRooms() {
        if (_state.value.link == LinkState.OPEN && _state.value.room == null) {
            send(T.ROOM_PUBLIC_LIST, JSONObject())
        }
    }

    /** 0.24.0 自由联机：免密码直接加入公共牌桌 */
    fun joinPublicRoom(code: String) {
        val st = _state.value
        if (st.link != LinkState.OPEN) {
            notice("提示", "尚未连接服务器")
            return
        }
        if (st.nickname.isBlank()) {
            notice("提示", "请先填写昵称再上桌")
            return
        }
        val data = JSONObject()
        data.put("roomCode", code.trim().uppercase(Locale.US))
        data.put("nickname", st.nickname)
        pendingRoomPassword = ""
        send(T.ROOM_JOIN_PUBLIC, data)
        _state.update { it.copy(busy = true, notice = null) }
    }

    fun setReady(ready: Boolean) {
        val data = JSONObject()
        data.put("ready", ready)
        send(T.ROOM_READY, data)
    }

    fun startGame() {
        send(T.ROOM_START, JSONObject())
    }

    fun kick(seat: Int) {
        val data = JSONObject()
        data.put("targetSeat", seat)
        send(T.ROOM_KICK, data)
    }

    /** 房主补位内置机器人：不带 count，由服务端把所有空位补满机器人 */
    fun fillBots() {
        send(T.ROOM_FILL_BOTS, JSONObject())
    }

    fun dissolve() {
        send(T.ROOM_DISSOLVE, JSONObject())
    }

    /** 结算页「准备」：4 家都准备好（机器人自动准备）服务端立即开下一局 */
    fun readyForNextRound() {
        markPending(T.ROOM_READY)
        val data = JSONObject()
        data.put("ready", true)
        send(T.ROOM_READY, data)
    }

    /** 旧入口（异常打回等待室后的兜底续开）：服务端等价按本家准备处理 */
    fun nextRound() {
        markPending(T.ROOM_NEXT_ROUND)
        send(T.ROOM_NEXT_ROUND, JSONObject())
    }

    /** 0.16.0 房主切换「自动续局」：开启后结算页倒计时自动开下一局 */
    fun setAutoNext(on: Boolean) {
        val data = JSONObject()
        data.put("on", on)
        send(T.ROOM_AUTO_NEXT, data)
    }

    /** 0.20.0 房主选择玩法：standard = 原规则，fast = 速升规则（仅等待页/整场结束后可切） */
    fun setRuleMode(mode: String) {
        val data = JSONObject()
        data.put("mode", mode)
        send(T.ROOM_RULE_MODE, data)
    }

    /** 语音播报开/关（持久化） */
    fun setVoice(enabled: Boolean) {
        prefs.voiceEnabled = enabled
        _state.update { it.copy(voiceEnabled = enabled) }
    }

    fun setMusic(enabled: Boolean) {
        prefs.musicEnabled = enabled
        _state.update { it.copy(musicEnabled = enabled) }
    }

    fun setSfx(enabled: Boolean) {
        prefs.sfxEnabled = enabled
        _state.update { it.copy(sfxEnabled = enabled) }
    }

    /** 切换语音口音：mandarin=普通话 / datong=大同话 */
    fun setVoiceLang(lang: String) {
        prefs.voiceLang = lang
        _state.update { it.copy(voiceLang = lang) }
    }

    /** 切换播报音色：male=男声 / female=女声 */
    fun setVoiceGender(gender: String) {
        prefs.voiceGender = gender
        _state.update { it.copy(voiceGender = gender) }
    }

    fun selectTheme(id: String) {
        val normalized = normalizeThemeId(id)
        prefs.themeId = normalized
        _state.update { it.copy(themeId = normalized) }
    }

    /** 旧版本存档（classic / loess / greatwall / apricot）统一落到方案一 wood；0.23 三套旧主题映射到新三套。 */
    private fun normalizeThemeId(id: String): String = when (id.trim().lowercase()) {
        "wood", "postcard", "lamp" -> id.trim().lowercase()
        "mojing" -> "wood"
        "denghui" -> "lamp"
        "shiqing" -> "postcard"
        else -> "wood"
    }

    fun clearRecords() {
        prefs.matchRecords = ""
        _state.update { it.copy(records = emptyList()) }
    }

    /** 显式托管开/关 */
    fun setAutoPlay(on: Boolean) {
        val data = JSONObject()
        data.put("auto", on)
        send(T.ROOM_AUTO, data)
    }

    // ---------------------------------------------------------------- 对局上行（只发意图）

    /** 亮主 / 反主：1 张大王亮主，2 张大王反主（服务端校验张数是否严格更多） */
    fun declare(cardIds: List<String>) {
        if (cardIds.isEmpty()) return
        val data = JSONObject()
        data.put("cardIds", JSONArray(cardIds))
        markPending(T.GAME_DECLARE)
        send(T.GAME_DECLARE, data)
    }

    /** 庄家埋底：正好 6 张 */
    fun bury(cards: List<String>) {
        if (cards.size != BURY_COUNT) {
            notice("提示", "埋底必须正好 $BURY_COUNT 张")
            return
        }
        val data = JSONObject()
        data.put("cards", JSONArray(cards))
        markPending(T.GAME_BURY)
        send(T.GAME_BURY, data)
    }

    /** 摘星：扣大王（1~3 张，服务端校验底牌是否够退） */
    fun zhaixing(cardIds: List<String>) {
        if (cardIds.isEmpty()) return
        val data = JSONObject()
        data.put("cardIds", JSONArray(cardIds))
        // 乐观置位：扣王成功后服务端只广播 game.zhaixingSubmitted；被拒时 onError 会复位
        _state.update { it.copy(zhaixingSubmitted = true) }
        markPending(T.GAME_ZHAIXING)
        send(T.GAME_ZHAIXING, data)
    }

    /** 不扣王 / 跳过摘星 */
    fun skipZhaixing() {
        // 跳过不组播任何确认帧，本地先置位避免重复点击；进入下一阶段由相位切换复位
        _state.update { it.copy(zhaixingSubmitted = true) }
        markPending(T.GAME_ZHAIXING_SKIP)
        send(T.GAME_ZHAIXING_SKIP, JSONObject())
    }

    fun sendQuickChat(text: String) {
        val data = JSONObject()
        data.put("text", text)
        send(T.GAME_CHAT, data)
    }

    /** 开关局内语音（本地偏好，不同步服务器；关闭后不再显示说话键也不自动播放） */
    fun setVoiceChatEnabled(enabled: Boolean) {
        prefs.voiceChatEnabled = enabled
        _state.update { it.copy(voiceChatEnabled = enabled) }
    }

    /** 发送一条局内语音（AMR-NB base64，最长约 10 秒） */
    fun sendVoice(mime: String, base64: String, durationMs: Int) {
        if (!_state.value.voiceChatEnabled) return
        val data = JSONObject()
        data.put("mime", mime)
        data.put("data", base64)
        data.put("durationMs", durationMs)
        send(T.GAME_VOICE, data)
    }

    /**
     * 0.24.0 四人实时连麦开/关（持久化偏好；进房后自动与同桌连麦）。
     * @return false 表示麦克风启动失败（未授权/被占用），保持关闭。
     */
    fun setLiveVoiceEnabled(enabled: Boolean): Boolean {
        if (!enabled) {
            stopLiveAudio(sendLeave = true)
            prefs.liveVoiceEnabled = false
            _state.update { it.copy(liveVoiceEnabled = false, liveMuted = false) }
            return true
        }
        prefs.liveVoiceEnabled = true
        liveEngine.setMuted(false)
        liveEngine.setPaused(false)
        _state.update { it.copy(liveVoiceEnabled = true, liveMuted = false) }
        if (_state.value.room != null && _state.value.link == LinkState.OPEN) {
            if (!liveEngine.start()) {
                prefs.liveVoiceEnabled = false
                _state.update { it.copy(liveVoiceEnabled = false) }
                return false
            }
            syncLiveVoice()
        }
        return true
    }

    /** 本地静音：只是不再上传自己的声音，仍能听其他牌友连麦 */
    fun setLiveMuted(muted: Boolean) {
        liveEngine.setMuted(muted)
        _state.update { it.copy(liveMuted = muted) }
    }

    /** 按住说话录音期间暂停实时连麦采集，松手后恢复（避免抢麦克风） */
    fun setLivePaused(paused: Boolean) {
        liveEngine.setPaused(paused)
    }

    /** 实时连麦引擎每 40ms 回调一帧 PCM base64；只在已开启、未静音、在房且连接正常时发送 */
    private fun sendLiveFrame(pcmBase64: String) {
        val st = _state.value
        if (!st.liveVoiceEnabled || st.liveMuted || st.link != LinkState.OPEN || st.room == null) return
        val data = JSONObject()
        data.put("pcm", pcmBase64)
        send(T.VOICE_LIVE_FRAME, data)
    }

    /** 根据当前房间状态同步实时连麦：自动加入、更新听众通道 */
    private fun syncLiveVoice() {
        val st = _state.value
        val room = st.room
        if (!st.liveVoiceEnabled || room == null || st.link != LinkState.OPEN) {
            return
        }
        if (!liveEngine.isRunning && !liveEngine.start()) {
            prefs.liveVoiceEnabled = false
            _state.update { it.copy(liveVoiceEnabled = false) }
            notice("提示", "无法启动麦克风，实时连麦已关闭；请检查麦克风权限或是否被其他应用占用")
            return
        }
        if (!liveVoiceJoined) {
            send(T.VOICE_LIVE_JOIN, JSONObject())
            liveVoiceJoined = true
        }
        liveEngine.setPeers(
            room.liveSeats.filter { seat ->
                seat != room.mySeat && room.seat(seat)?.let { it.occupied && !it.isBot } == true
            },
        )
    }

    /** 停止本地连麦（可选先通知服务器退出）；不动 liveVoiceEnabled 偏好 */
    private fun stopLiveAudio(sendLeave: Boolean) {
        if (sendLeave && liveVoiceJoined && _state.value.link == LinkState.OPEN && _state.value.room != null) {
            send(T.VOICE_LIVE_LEAVE, JSONObject())
        }
        liveVoiceJoined = false
        liveEngine.stop()
        if (_state.value.liveMuted) _state.update { it.copy(liveMuted = false) }
    }

    /** 供牌桌交互（麦克风权限被拒、录音过短等）弹本地提示，不经过服务器 */
    fun postNotice(message: String, code: String = "提示") {
        notice(code, message)
    }

    /** 出牌：1~3 张，能不能出以服务端判定为准 */
    fun play(cards: List<String>) {
        if (cards.isEmpty() || cards.size > MAX_PLAY_CARDS) return
        val data = JSONObject()
        data.put("cards", JSONArray(cards))
        markPending(T.GAME_PLAY)
        send(T.GAME_PLAY, data)
    }

    fun leave() {
        stopLiveAudio(sendLeave = true)
        send(T.ROOM_LEAVE, JSONObject())
        pendingRoomPassword = ""
        prefs.token = null
        _state.update { it.copy(token = null, publicRooms = emptyList()).withoutRound() }
    }

    /** 更新昵称：只影响之后建房/进房，服务端已进房的名字不会变 */
    fun updateNickname(nickname: String) {
        val nick = nickname.trim()
        if (nick.isEmpty()) return
        prefs.nickname = nick
        _state.update { it.copy(nickname = nick) }
    }

    fun clearNotice() {
        _state.update { it.copy(notice = null) }
    }

    // ------------------------------------------------------------------ WsClient 回调

    /** 发送 hello：优先带 token 以恢复会话/房间；token 可能已被服务端淘汰 */
    private fun sendHello() {
        val token = _state.value.token
        val data = JSONObject()
        data.put("protocolVersion", PROTOCOL_VERSION)
        data.put("clientVersion", CLIENT_VERSION)
        if (token != null) data.put("sessionToken", token)
        helloSentWithToken = token != null
        send(T.HELLO, data)
    }

    override fun onOpen() {
        // 每次新 WebSocket 连接允许一次「带旧 token 被拒 → 清 token 重发 hello」
        helloRetriedWithoutToken = false
        sendHello()
    }

    override fun onText(text: String) {
        val json = try {
            JSONObject(text)
        } catch (e: Exception) {
            log("收到无法解析的帧：${text.take(60)}", LogLine.Kind.BAD)
            return
        }
        val type = json.optString("type")
        val data = json.optJSONObject("data") ?: JSONObject()
        val serverTs = json.optLong("ts", 0L)
        runCatching { dispatch(type, data, serverTs) }.onFailure {
            log("处理 $type 出错：${it.message}", LogLine.Kind.BAD)
        }
    }

    override fun onClosed(reason: String, fatal: Boolean) {
        liveVoiceJoined = false
        liveEngine.stop()
        if (!wantConnection) {
            _state.update { it.copy(link = LinkState.IDLE, linkHint = reason) }
            return
        }
        log(if (fatal) "连接被拒绝：$reason" else "连接断开：$reason", LogLine.Kind.BAD)
        if (fatal) {
            // 指纹不匹配 / 证书与地址不匹配 / 明文被禁：重试没有意义，停下并直接告诉玩家为什么
            wantConnection = false
            connectWatchJob?.cancel()
            reconnectJob?.cancel()
            _state.update { it.copy(link = LinkState.FAILED, linkHint = reason, busy = false) }
            notice("连不上服务器", reason)
            return
        }
        _state.update { it.copy(link = LinkState.RETRYING, linkHint = reason, busy = false) }
        scheduleReconnect()
    }

    // ------------------------------------------------------------------ 帧分发

    private fun dispatch(type: String, data: JSONObject, serverTs: Long) {
        // 收到任何业务帧都说明上一笔上行动作已被服务端处理（成功帧或 error 帧）
        if (type != T.PONG && type != T.PING) {
            _state.update { if (it.pending != null) it.copy(pending = null) else it }
        }
        when (type) {
            T.HELLO_OK -> {
                reconnectAttempt = 0
                connectWatchJob?.cancel()
                helloSentWithToken = false
                _state.update {
                    it.copy(
                        link = LinkState.OPEN,
                        linkHint = "已连接",
                        playerId = data.strOrNull("playerId") ?: it.playerId,
                    )
                }
                // 重连恢复房间后，room.state 到达时会自动 syncLiveVoice() 重新加入连麦
            }

            T.SESSION_ISSUED -> {
                val token = data.optString("token", "")
                val seat = data.optInt("seat", 0)
                prefs.token = token
                _state.update { it.copy(token = token, mySeat = seat) }
            }

            T.LOBBY_PUBLIC_ROOMS -> {
                _state.update { it.copy(publicRooms = Parse.publicRooms(data.optJSONArray("rooms"))) }
            }

            T.ROOM_STATE -> onRoomState(data, serverTs)

            T.ROOM_KICKED -> {
                stopLiveAudio(sendLeave = false)
                prefs.token = null
                _state.update { it.copy(token = null).withoutRound() }
                log("你已被房主移出房间", LogLine.Kind.BAD)
            }

            T.ROOM_DISSOLVED -> {
                stopLiveAudio(sendLeave = false)
                prefs.token = null
                _state.update { it.copy(token = null).withoutRound() }
                log("房间已解散（或公共牌桌已重置）", LogLine.Kind.BAD)
            }

            T.ROOM_FINISHED -> {
                val team = data.optInt("winnerTeam", -1)
                log("全场比赛结束：${teamLabel(team)} 打过 A，赢下本场", LogLine.Kind.GOOD)
            }

            T.GAME_DEALT -> onDealt(data)
            T.GAME_PLAYED -> onPlayed(data)
            T.GAME_TURN -> onTurn(data)
            T.GAME_TRICK_END -> onTrickEnd(data)
            T.GAME_SETTLED -> onSettled(data)
            T.GAME_SYNC -> onSync(data)

            T.GAME_DECLARE_WINDOW -> {
                val ms = data.optLong("windowMs", 15000)
                val deadline = longOrNullCompat(data, "deadline")
                _state.update {
                    it.copy(windowDeadline = deadline, declaredCount = 0, declaredSeat = null)
                }
                log("亮主开始：${ms / 1000} 秒内可用大王亮主，两张可反主")
            }

            T.GAME_DECLARED -> {
                val nick = data.optString("nick", "有人")
                val count = data.optInt("bigJokerCount", 1)
                val counter = data.optBoolean("isCounter", false)
                val seat = data.intOrNull("seat")
                _state.update {
                    it.copy(declaredCount = count, declaredSeat = seat ?: it.declaredSeat)
                }
                declareLoggedThisDeal = true
                log(
                    if (counter) "$nick 用 $count 张大王反主" else "$nick 亮主（$count 张大王）",
                    LogLine.Kind.GOOD,
                )
            }

            T.GAME_TRUMP_DECIDED -> {
                val suit = data.strOrNull("trumpSuit")
                val dealer = data.optInt("dealerSeat", 0)
                val reason = data.optString("reason", "")
                _state.update { it.copy(windowDeadline = null) }
                log("定主：${suitName(suit)}，庄家 ${seatName(dealer)}（${reasonText(reason)}）")
            }

            T.GAME_REDEAL -> {
                _state.update {
                    it.copy(windowDeadline = null, declaredCount = 0, declaredSeat = null)
                }
                log("本轮无人亮主，重新发牌（第 ${data.optInt("attempt", 0)} 次）")
            }

            T.GAME_BOTTOM_TAKEN -> {
                val seat = data.optInt("seat", 0)
                val handCount = data.optInt("handCount", 45)
                _state.update {
                    it.copy(
                        handCounts = it.handCounts.patched(seat, handCount),
                        // 服务端埋底没有专门的 deadline 帧，这里用本地时间 +30s 只做展示倒计时
                        windowDeadline = System.currentTimeMillis() + BURY_WINDOW_MS,
                    )
                }
                log(
                    "庄家 ${seatName(seat)} 收底 $handCount 张，" +
                        "需埋回 ${data.optInt("buryCount", 6)} 张",
                )
            }

            T.GAME_BURIED -> {
                val jokers = data.optInt("bigJokers", 0)
                val handCount = data.optInt("handCount", 39)
                val seat = data.intOrNull("seat")
                val reveal = data.optBoolean("bottomRevealed", false)
                val bottom = Parse.cards(data.optJSONArray("bottomCards"))
                _state.update { st ->
                    st.copy(
                        handCounts = if (seat != null) st.handCounts.patched(seat, handCount) else st.handCounts,
                        bottomJokers = jokers,
                        bottomRevealed = st.bottomRevealed || reveal,
                        bottomCards = if (reveal && bottom.isNotEmpty()) bottom else st.bottomCards,
                    )
                }
                val text = "庄家埋底完成，剩 $handCount 张"
                log(
                    if (jokers > 0) {
                        "$text（埋入 $jokers 个大王，触发摘星，底牌公开）"
                    } else {
                        text
                    },
                )
            }

            T.GAME_BURY_NOTICE -> log(data.optString("text", "有人扣了王"))

            T.GAME_ZHAIXING_WINDOW -> {
                val inBottom = data.optInt("bigJokerInBottom", 0)
                val extended = data.optBoolean("extended", false)
                _state.update { st ->
                    // 0.20.1：扣王窗口延长只更新截止时间，不能把已表态玩家的 zhaixingSubmitted 复位
                    val sameKouwang = extended && st.room?.phase == "KOUWANG"
                    st.copy(
                        windowDeadline = longOrNullCompat(data, "deadline"),
                        zhaixingSubmitted = if (sameKouwang) st.zhaixingSubmitted else false,
                        zhaixingSubmittedCount = if (sameKouwang) st.zhaixingSubmittedCount else 0,
                    )
                }
                if (extended) {
                    log(
                        data.optString("hint", "还有玩家的大王没扣入底牌，必须点「全扣」后才能开始出牌"),
                        LogLine.Kind.BAD,
                    )
                } else {
                    log("扣王阶段：底牌已有 $inBottom 个大王，手上大王可扣入")
                }
            }

            T.GAME_ZHAIXING_SUBMITTED -> {
                val seat = data.intOrNull("seat")
                val mySeat = _state.value.mySeat
                _state.update {
                    it.copy(
                        zhaixingSubmitted = it.zhaixingSubmitted || seat == mySeat,
                        zhaixingSubmittedCount = it.zhaixingSubmittedCount + 1,
                    )
                }
                log("${data.optString("nick", "有人")} 扣了 ${data.optInt("count", 0)} 个大王")
            }

            T.GAME_ZHAIXING_RESULT -> {
                val reveal = data.optBoolean("bottomRevealed", false)
                val bottom = Parse.cards(data.optJSONArray("bottomCards"))
                _state.update {
                    it.copy(
                        windowDeadline = null,
                        bottomJokers = data.optInt("bigJokerInBottom", it.bottomJokers),
                        bottomRevealed = it.bottomRevealed || reveal,
                        bottomCards = if (reveal && bottom.isNotEmpty()) bottom else it.bottomCards,
                    )
                }
                log(
                    "扣王结束，底牌共 ${data.optInt("bigJokerInBottom", 0)} 个大王",
                    LogLine.Kind.GOOD,
                )
            }

            T.GAME_ZHAIXING_REJECTED -> log(
                "扣王未生效：${data.optString("reason", "原因未知")}",
                LogLine.Kind.BAD,
            )

            T.GAME_CHAT -> {
                val nick = data.optString("nick", "牌友")
                val text = data.optString("text", "")
                val seat = data.intOrNull("seat") ?: -1
                if (text.isNotBlank()) {
                    _state.update {
                        it.copy(lastChat = ChatEvent(System.nanoTime(), seat, nick, text))
                    }
                    log("$nick：$text")
                }
            }

            T.GAME_VOICE -> {
                val nick = data.optString("nick", "牌友")
                val seat = data.intOrNull("seat") ?: -1
                val mime = data.optString("mime", "")
                val payload = data.optString("data", "")
                val durationMs = data.optInt("durationMs", 0)
                if (seat != _state.value.room?.mySeat && mime.isNotBlank() && payload.isNotBlank() && durationMs > 0) {
                    if (_state.value.voiceChatEnabled) {
                        _state.update {
                            it.copy(
                                lastVoice = VoiceEvent(
                                    id = System.nanoTime(),
                                    seat = seat,
                                    nick = nick,
                                    mime = mime,
                                    data = payload,
                                    durationMs = durationMs,
                                ),
                            )
                        }
                    }
                    log("$nick 发来 ${durationMs / 1000.0} 秒语音")
                }
            }

            // 0.24.0 四人实时连麦：只把 PCM 帧交给音频引擎，不触发 StateFlow 重组；不写日志避免刷屏
            T.VOICE_LIVE_FRAME -> {
                if (_state.value.liveVoiceEnabled) {
                    val seat = data.optInt("seat", -1)
                    val pcm = data.optString("pcm", "")
                    if (seat >= 0 && seat != _state.value.room?.mySeat && pcm.isNotEmpty()) {
                        liveEngine.onFrame(seat, pcm)
                    }
                }
            }

            T.GAME_PLAYER_AUTO -> {
                val reason = data.optString("reason", "")
                if (reason == "auto_off" || data.optBoolean("cancel", false)) {
                    log("${data.optString("nick", "有人")} 已取消托管")
                } else {
                    log("${data.optString("nick", "有人")} 已转托管")
                }
            }

            T.GAME_ABORTED -> {
                _state.update {
                    it.copy(
                        hand = emptyList(),
                        turn = null,
                        trick = emptyList(),
                        playedCards = emptyList(),
                        windowDeadline = null,
                        settlement = null,
                        lastTrick = null,
                    )
                }
                log("本局已作废：${abortText(data.optString("reason", ""))}", LogLine.Kind.BAD)
            }

            T.ERROR -> onError(data)
        }
    }

    private var settleSyncAskedRound = -1

    /** 0.16.0 结算页兜底：收到 SETTLING 但结算数据为空时，稍后请服务端补发一次 game.settled */
    private fun scheduleSettlementSync(roundNo: Int) {
        if (settleSyncAskedRound == roundNo) return
        settleSyncAskedRound = roundNo
        scope.launch {
            delay(700)
            val st = _state.value
            if (st.room?.phase == "SETTLING" && st.room.roundNo == roundNo && st.settlement == null) {
                send(T.ROOM_SYNC, JSONObject())
            }
        }
    }

    private fun onRoomState(data: JSONObject, serverTs: Long = 0L) {
        // 已主动离开房间（leave() 把 token 清空）后收到的 room.state 一律丢弃：
        // 否则离开瞬间在途的广播会把刚清掉的 room 又设回来，卡在 0 张牌的牌桌。
        // 正常的进房/重连路径都是先收到 session.issued（设 token）再收到 room.state。
        if (_state.value.token == null) return
        val room = Parse.roomState(data)
        val previous = _state.value.room
        val roundEnded = previous != null && previous.inRound && !room.inRound
        val phaseChanged = previous?.phase != room.phase
        val clockOffset = if (serverTs > 0) serverTs - System.currentTimeMillis() else _state.value.serverClockOffsetMs
        _state.update { st ->
            var next = st.copy(
                room = room,
                mySeat = room.mySeat,
                roomPassword = st.roomPassword.ifEmpty { pendingRoomPassword },
                busy = false,
                serverClockOffsetMs = clockOffset,
                xianPoints = room.game.xianPoints,
                dealerPoints = room.game.dealerPoints,
                bottomJokers = room.game.bottomJokers,
                bottomRevealed = room.game.bottomRevealed,
                bottomCards = room.game.bottomCards,
                seatPoints = room.game.seatPoints,
                handCounts = room.game.handCounts,
                hand = if (roundEnded) emptyList() else st.hand,
                turn = if (roundEnded) null else st.turn,
                trick = if (roundEnded) emptyList() else st.trick,
                playedCards = if (roundEnded) emptyList() else st.playedCards,
            )
            if (phaseChanged) {
                next = when (room.phase) {
                    "DEALING" -> next.copy(
                        settlement = null,
                        lastTrick = null,
                        lastTrickPlays = emptyList(),
                        playedCards = emptyList(),
                        bottomRevealed = false,
                        bottomCards = emptyList(),
                        seatPoints = List(4) { 0 },
                        windowDeadline = null,
                        declaredCount = 0,
                        declaredSeat = null,
                        zhaixingSubmitted = false,
                        zhaixingSubmittedCount = 0,
                    )
                    "DECLARE" -> next.copy(
                        windowDeadline = null,
                        declaredCount = 0,
                        declaredSeat = null,
                    )
                    "BURY" -> next.copy(
                        // 埋底没有专门的 deadline 帧，先用本地时间估一个展示倒计时，game.bottomTaken 再校准
                        windowDeadline = System.currentTimeMillis() + BURY_WINDOW_MS,
                        declaredCount = 0,
                        declaredSeat = null,
                    )
                    "KOUWANG" -> next.copy(zhaixingSubmitted = false, zhaixingSubmittedCount = 0)
                    "PLAYING", "SETTLING" -> next.copy(windowDeadline = null, zhaixingSubmitted = false)
                    else -> next
                }
            }
            next
        }
        // 0.16.0：SETTLING 阶段结算数据为空（重连/错过实时帧）→ 请服务端补发 game.settled
        if (room.phase == "SETTLING" && _state.value.settlement == null) {
            scheduleSettlementSync(room.roundNo)
        }
        // 0.24.0：进房/换房/断线恢复后同步实时连麦（加入 + 更新听筒）
        syncLiveVoice()
    }

    private var declareLoggedThisDeal = false

    private fun onDealt(data: JSONObject) {
        val hand = Parse.cards(data.optJSONArray("hand"))
        val reason = data.strOrNull("reason") ?: "deal"
        val mySeat = _state.value.mySeat
        _state.update {
            it.copy(
                hand = hand,
                handCounts = it.handCounts.patched(mySeat, hand.size),
                // 新一局（含整副重发）的首批发牌清空记牌器；后续批次 / 收底 / 埋底 / 摘星不动已出牌记录
                playedCards = if (reason == "new") emptyList() else it.playedCards,
            )
        }
        if (reason == "new") declareLoggedThisDeal = false
        when (reason) {
            // 0.8.0：发牌途中若已有人亮主/反主，后续批次不再用「发牌中」覆盖那条关键日志
            "deal" -> if (!declareLoggedThisDeal) log("发牌中：已发 ${hand.size} 张")
            "new" -> log("开始发牌：已发 ${hand.size} 张")
            "bottom" -> log("你收了底牌：${hand.size} 张，请埋回 ${data.optInt("mustBury", 6)} 张")
            "bury" -> log("埋底完成，手牌 ${hand.size} 张")
            "zhaixing" -> {
                val returned = Parse.cards(data.optJSONArray("returned")).size
                log("摘星成功：退还 $returned 张，手牌 ${hand.size} 张", LogLine.Kind.GOOD)
            }
            "sync" -> log("已同步手牌（${hand.size} 张）")
            else -> log("发牌完成：${hand.size} 张")
        }
    }

    private fun onPlayed(data: JSONObject) {
        val seat = data.optInt("seat", -1)
        val cards = Parse.cards(data.optJSONArray("cards"))
        val auto = data.optBoolean("auto", false)
        val handCount = data.intOrNull("handCount")
        val mine = seat == _state.value.mySeat
        _state.update { st ->
            val hand = if (mine) {
                val ids = cards.map { it.id }.toSet()
                st.hand.filterNot { ids.contains(it.id) }
            } else {
                st.hand
            }
            val currentLeaderSeat = data.intOrNull("currentLeaderSeat") ?: st.leaderSeat
            val seenIds = st.playedCards.mapTo(HashSet()) { it.id }
            val freshPlayed = cards.filter { seenIds.add(it.id) }
            st.copy(
                hand = hand,
                handCounts = if (handCount != null) st.handCounts.patched(seat, handCount) else st.handCounts,
                trick = st.trick + TrickPlay(seat, cards, auto),
                leaderSeat = currentLeaderSeat,
                playedCards = if (freshPlayed.isEmpty()) st.playedCards else st.playedCards + freshPlayed,
            )
        }
        val names = cards.joinToString(" ") { it.label }
        log("${seatName(seat)} 出 $names${if (auto) "（托管）" else ""}")
    }

    private fun onTurn(data: JSONObject) {
        val seat = data.optInt("seat", 0)
        val deadline = longOrNullCompat(data, "deadline")
        val trickIndex = data.optInt("trickIndex", 0)
        val turn = TurnInfo(
            seat = seat,
            deadline = deadline,
            trickIndex = trickIndex,
            leadSuit = data.strOrNull("leadSuit"),
            leadCount = data.intOrNull("leadCount"),
            leadType = data.strOrNull("leadType"),
        )
        val handCount = data.intOrNull("handCount")
        _state.update { st ->
            val newTrick = st.turn?.trickIndex != trickIndex
            st.copy(
                turn = turn,
                handCounts = if (handCount != null) st.handCounts.patched(seat, handCount) else st.handCounts,
                trick = if (newTrick) emptyList() else st.trick,
                leaderSeat = if (newTrick) null else st.leaderSeat,
            )
        }
    }

    private fun onTrickEnd(data: JSONObject) {
        val winner = data.optInt("winnerSeat", 0)
        val points = data.optInt("points", 0)
        val xianTotal = data.optInt("xianTotal", 0)
        val dealerTotal = data.optInt("dealerTotal", 0)
        val trickIndex = data.optInt("trickIndex", 0)
        val seatPoints = data.arrayOrEmpty("seatPoints").intList().let {
            if (it.size >= 4) it else listOf(0, 0, 0, 0)
        }
        val result = TrickResult(
            trickIndex = trickIndex,
            winnerSeat = winner,
            points = points,
            xianTotal = xianTotal,
            dealerTotal = dealerTotal,
            isLastTrick = data.optBoolean("isLastTrick", false),
            leadSuit = data.strOrNull("leadSuit"),
            pattern = data.strOrNull("pattern"),
            seatPoints = seatPoints,
        )
        _state.update {
            it.copy(
                xianPoints = xianTotal,
                dealerPoints = dealerTotal,
                lastTrick = result,
                lastTrickPlays = if (it.trick.isNotEmpty()) it.trick else it.lastTrickPlays,
                seatPoints = seatPoints,
            )
        }
        val who = if (winner % 2 == _state.value.mySeat % 2) "我方" else "对方"
        log(
            "第 $trickIndex 轮 ${seatName(winner)} 拿下" +
                (if (points > 0) "（+$points 分，$who）" else ""),
            if (points > 0 && winner % 2 == _state.value.mySeat % 2) LogLine.Kind.GOOD else LogLine.Kind.INFO,
        )
    }

    private var lastRecordedKey = ""

    private fun onSettled(data: JSONObject) {
        val xianFinal = data.optInt("xianFinal", 0)
        val laodi = data.optBoolean("laodi", false)
        val bottomPoints = data.optInt("bottomPoints", 0)
        val team = data.optInt("winnerTeam", -1)
        val upgrade = data.optJSONObject("upgrade")
        val levels = upgrade?.optInt("levels", 0) ?: 0
        val reason = upgrade?.optString("reason", "none") ?: "none"
        val rollbackObj = upgrade?.optJSONObject("rollback")
        val rollback = rollbackObj?.let {
            LevelRollback(
                team = it.optInt("team", team),
                from = it.optString("from", ""),
                to = it.optString("to", ""),
                card = it.optString("card", ""),
            )
        }
        val promotionObj = upgrade?.optJSONObject("promotion")
        val promotion = promotionObj?.let {
            LevelPromotion(
                team = it.optInt("team", team),
                from = it.optString("from", ""),
                to = it.optString("to", "J"),
                trigger = it.optString("trigger", ""),
            )
        }
        val settlement = Settlement(
            roundNo = data.optInt("roundNo", 0),
            xianTrick = data.optInt("xianTrick", 0),
            dealerTrick = data.optInt("dealerTrick", 0),
            laodi = laodi,
            bottomPoints = bottomPoints,
            bottomCards = Parse.cards(data.optJSONArray("bottomCards")),
            bottomJokers = data.optInt("bottomJokers", 0),
            xianFinal = xianFinal,
            threshold = data.optInt("threshold", 120),
            winnerTeam = team,
            upgradeLevels = levels,
            upgradeReason = reason,
            nextDealerSeat = data.optInt("dealerSeat", 0),
            levels = data.arrayOrEmpty("levels").strList().let { if (it.size >= 2) it else listOf("3", "3") },
            scores = data.arrayOrEmpty("scores").intList().let { if (it.size >= 2) it else listOf(0, 0) },
            scoreChanges = data.arrayOrEmpty("scoreChanges").intList()
                .let { if (it.size >= 2) it else listOf(0, 0) },
            matchOver = data.optBoolean("matchOver", false),
            matchWinner = data.intOrNull("matchWinner"),
            rollback = rollback,
            fastPromotion = promotion,
        )
        // 0.16.0：实时帧与重连补发可能各来一次同局结算，只记一次战绩/日志
        val duplicate = _state.value.settlement?.roundNo == settlement.roundNo
        if (!duplicate) {
            val label = teamLabel(team)
            val iWon = team == _state.value.room?.myTeam
            val recordLine = runCatching {
                val time = java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.CHINA).format(java.util.Date())
                "$time  ${if (iWon) "我方胜" else "对方胜"}  闲${settlement.xianTrick}:庄${settlement.dealerTrick}  " +
                    "闲家${settlement.xianFinal}分  " +
                    when {
                        rollback != null -> "速升回退：庄家回${rollback.to}"
                        promotion != null -> if (promotion.trigger == "level3-jokers") {
                            "打3三王速升：${promotion.from}→${promotion.to}"
                        } else {
                            "三王抠底速升：闲家${promotion.from}→${promotion.to}"
                        }
                        levels > 0 -> if (reason == "zhaixing") "摘星升${levels}级" else "升${levels}级"
                        else -> "不升级"
                    }
            }.getOrNull()
            val recordKey = "${settlement.roundNo}:${settlement.xianFinal}:${settlement.winnerTeam}"
            if (recordLine != null && recordKey != lastRecordedKey) {
                lastRecordedKey = recordKey
                val lines = (listOf(recordLine) + prefs.matchRecords.split("\n").filter { it.isNotBlank() }).take(50)
                prefs.matchRecords = lines.joinToString("\n")
                _state.update { it.copy(records = lines) }
            }
            val detail = if (laodi) {
                "闲家 $xianFinal 分，抠底成功（底分 $bottomPoints 翻一倍）"
            } else {
                "闲家 $xianFinal 分，庄家保底成功"
            }
            if (rollback != null) {
                log(
                    "本局结束：$detail；闲家用${rollback.card}抠底成功，庄家继续坐庄、级别回${rollback.to}（双方不升级、积分不变）",
                    LogLine.Kind.GOOD,
                )
            } else if (promotion != null) {
                val tip = if (promotion.trigger == "level3-jokers") {
                    "打3三王入底，$label 直接升到 ${promotion.to}（${promotion.from}→${promotion.to}，不按 +9 到 Q）"
                } else {
                    "打J/A三王抠底成功，闲家直接升到 ${promotion.to}（${promotion.from}→${promotion.to}）"
                }
                log("本局结束：$detail；速升直达：$tip", LogLine.Kind.GOOD)
            } else if (levels > 0) {
                val why = if (reason == "zhaixing") "（摘星：底牌 ${settlement.bottomJokers} 个大王，每个 3 级）" else ""
                log("本局结束：$detail；$label 胜，升 $levels 级$why", LogLine.Kind.GOOD)
            } else {
                log("本局结束：$detail；$label 胜，不升级", LogLine.Kind.GOOD)
            }
        }
        _state.update {
            it.copy(
                hand = emptyList(),
                turn = null,
                trick = emptyList(),
                windowDeadline = null,
                bottomJokers = settlement.bottomJokers,
                settlement = settlement,
            )
        }
    }

    /** 重连同步：game.sync 带本墩已出的牌、当前出牌人、桌面分，覆盖式重建 */
    private fun onSync(data: JSONObject) {
        val trickIndex = data.optInt("trickIndex", 0)
        val currentSeat = data.intOrNull("currentSeat")
        val deadline = data.longOrNull("deadline")
        val phase = data.strOrNull("phase")
        val leadSuit = data.strOrNull("leadSuit")
        val leadCount = data.intOrNull("leadCount")
        val leadType = data.strOrNull("leadType")
        val plays = ArrayList<TrickPlay>()
        val arr = data.optJSONArray("plays")
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val p = arr.optJSONObject(i) ?: continue
                plays.add(TrickPlay(p.optInt("seat", 0), Parse.cards(p.optJSONArray("cards")), false))
            }
        }
        val counts = data.arrayOrEmpty("handCounts").intList()
        val seatPoints = data.arrayOrEmpty("seatPoints").intList()
        val reveal = data.optBoolean("bottomRevealed", false)
        val bottom = Parse.cards(data.optJSONArray("bottomCards"))
        val playedArray = data.optJSONArray("playedCards")
        val playedHistory = if (playedArray != null) Parse.cards(playedArray) else null
        _state.update { st ->
            val turn = if (currentSeat != null) {
                TurnInfo(currentSeat, deadline, trickIndex, leadSuit, leadCount, leadType)
            } else {
                null
            }
            val inWindow = phase == "DECLARE" || phase == "BURY" || phase == "KOUWANG"
            st.copy(
                xianPoints = data.optInt("xianTotal", st.xianPoints),
                dealerPoints = data.optInt("dealerTotal", st.dealerPoints),
                bottomJokers = data.optInt("bigJokerInBottom", st.bottomJokers),
                bottomRevealed = st.bottomRevealed || reveal,
                bottomCards = if (reveal && bottom.isNotEmpty()) bottom else st.bottomCards,
                seatPoints = if (seatPoints.size >= 4) seatPoints else st.seatPoints,
                handCounts = if (counts.size >= 4) counts else st.handCounts,
                playedCards = if (playedHistory != null) playedHistory else st.playedCards,
                turn = turn,
                trick = plays,
                windowDeadline = if (inWindow) deadline else null,
            )
        }
    }

    private fun onError(data: JSONObject) {
        val code = data.optString("code", "ERR_UNKNOWN")
        val message = data.optString("message", "服务端拒绝了这次请求")
        if (code == "ERR_SESSION") {
            // 0.24.0 登录修复：服务端在 hello 阶段拒绝旧 token 时不会进入已握手状态；
            // 这里清掉旧 token 后立刻重发一次不带 token 的 hello（每个连接只重试一次），
            // 不再卡在 CONNECTING 直到 11 秒超时；也不把底层错误码直接甩给玩家。
            val hadToken = _state.value.token != null
            prefs.token = null
            _state.update { it.copy(token = null) }
            if (hadToken && _state.value.link != LinkState.OPEN && !helloRetriedWithoutToken) {
                helloRetriedWithoutToken = true
                sendHello()
                _state.update { it.copy(linkHint = "登录状态已过期，正在重新登录…") }
                log("旧登录凭证已失效，已自动清除并重新登录", LogLine.Kind.INFO)
                return
            }
        }
        _state.update {
            it.copy(
                notice = Notice(code, message),
                busy = false,
                // 扣王窗口内被拒：把「已表态」复位，让玩家可以重选
                zhaixingSubmitted = if (it.room?.phase == "KOUWANG") false else it.zhaixingSubmitted,
            )
        }
        log("$code：$message", LogLine.Kind.BAD)
    }

    // ------------------------------------------------------------------ 内部工具

    /** 正在途中的上行动作：设 pending 并在 6 秒后兜底清掉（正常情况下收到下一帧就清了） */
    private fun markPending(type: String) {
        pendingJob?.cancel()
        _state.update { it.copy(pending = type) }
        pendingJob = scope.launch {
            delay(6000)
            _state.update { if (it.pending == type) it.copy(pending = null) else it }
        }
    }

    /** 四个座位的手牌数只替换其中一个 */
    private fun List<Int>.patched(seat: Int, count: Int): List<Int> {
        if (seat !in 0..3) return this
        val out = if (size >= 4) toMutableList() else MutableList(4) { this.getOrElse(it) { 0 } }
        out[seat] = count
        return out
    }

    /** 离开房间/断线时清掉所有牌桌临时状态 */
    private fun UiState.withoutRound(): UiState = copy(
        room = null,
        liveMuted = false,
        roomPassword = "",
        hand = emptyList(),
        turn = null,
        trick = emptyList(),
        playedCards = emptyList(),
        handCounts = List(4) { 0 },
        windowDeadline = null,
        declaredCount = 0,
        declaredSeat = null,
        zhaixingSubmitted = false,
        zhaixingSubmittedCount = 0,
        bottomJokers = 0,
        bottomRevealed = false,
        bottomCards = emptyList(),
        seatPoints = List(4) { 0 },
        lastTrickPlays = emptyList(),
        leaderSeat = null,
        lastTrick = null,
        settlement = null,
        pending = null,
        busy = false,
    )

    private fun open(url: String) {
        _state.update { it.copy(link = LinkState.CONNECTING, linkHint = "正在连接 $url") }
        ws.connect(url, _state.value.certPin.ifBlank { null })
    }

    private fun scheduleReconnect() {
        if (!wantConnection) return
        reconnectJob?.cancel()
        reconnectAttempt += 1
        val attempt = reconnectAttempt
        val waitMs = minOf(15000L, 1000L * (1 shl minOf(attempt - 1, 4)))
        _state.update {
            it.copy(link = LinkState.RETRYING, linkHint = "第 $attempt 次重连，${waitMs / 1000} 秒后重试")
        }
        reconnectJob = scope.launch {
            delay(waitMs)
            if (wantConnection) open(normalizeUrl(_state.value.serverUrl))
        }
    }

    private fun startPingLoop() {
        scope.launch {
            while (isActive) {
                delay(20_000)
                if (_state.value.link == LinkState.OPEN) send(T.PING, null)
            }
        }
    }

    private fun send(type: String, data: JSONObject?) {
        seq += 1
        val text = encodeFrame(type, seq, data)
        if (!ws.send(text)) {
            log("发送 $type 失败：当前未连接", LogLine.Kind.BAD)
        }
    }

    private fun log(text: String, kind: LogLine.Kind = LogLine.Kind.INFO) {
        val line = LogLine(clock(), text, kind)
        _state.update { it.copy(log = (it.log + line).takeLast(120)) }
    }

    private fun notice(code: String, message: String) {
        _state.update { it.copy(notice = Notice(code, message), busy = false) }
    }

    private fun seatName(seat: Int): String {
        val room = _state.value.room ?: return "座位$seat"
        val view = room.seat(seat)
        val nick = view?.nickname?.takeIf { it.isNotBlank() } ?: "座位$seat"
        return "$nick(S$seat)"
    }

    private fun teamLabel(team: Int): String {
        if (team < 0) return "无人"
        val myTeam = _state.value.room?.myTeam ?: (_state.value.mySeat % 2)
        return if (team == myTeam) "我方" else "对方"
    }

    private fun clock(): String {
        val now = Calendar.getInstance()
        return String.format(
            Locale.CHINA,
            "%02d:%02d:%02d",
            now.get(Calendar.HOUR_OF_DAY),
            now.get(Calendar.MINUTE),
            now.get(Calendar.SECOND),
        )
    }

    private fun reasonText(reason: String): String = when (reason) {
        "declare" -> "亮主定庄"
        "counter" -> "反主定庄"
        "fallback" -> "无人亮主，底牌兜底"
        "carry" -> "沿用上局"
        else -> reason
    }

    private fun abortText(reason: String): String = when (reason) {
        "server_restart" -> "服务端重启"
        "stalled" -> "整桌 3 分钟无进展"
        "empty" -> "房间已无人"
        "left" -> "有人中途离开"
        "ready_timeout" -> "结算页 5 分钟无人准备"
        else -> reason
    }

    /** deadline 可能是 Long / Int / null，统一按 Long 读 */
    private fun longOrNullCompat(obj: JSONObject, key: String): Long? {
        if (!obj.has(key) || obj.isNull(key)) return null
        return obj.optLong(key, 0L)
    }

    companion object {
        /** 埋底窗口 30 秒（对齐 server/src/game/session.ts beginBury 的 30_000），只用于本地展示倒计时 */
        const val BURY_WINDOW_MS = 30_000L

        /** 用户可能只填 IP 或 http://，统一补全：ws 默认 8080，wss 默认 8443 */
        fun normalizeUrl(raw: String): String {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return ""
            val withScheme = when {
                trimmed.startsWith("ws://") || trimmed.startsWith("wss://") -> trimmed
                trimmed.startsWith("http://") -> "ws://" + trimmed.removePrefix("http://")
                trimmed.startsWith("https://") -> "wss://" + trimmed.removePrefix("https://")
                else -> "ws://$trimmed"
            }
            val scheme = withScheme.substringBefore("://")
            val rest = withScheme.substringAfter("://")
            val authority = rest.substringBefore("/")
            val tail = rest.substring(authority.length)
            if (authority.isEmpty()) return ""
            val defaultPort = if (scheme == "wss") 8443 else 8080
            val withPort = if (authority.contains(":")) authority else "$authority:$defaultPort"
            return "$scheme://$withPort$tail"
        }
    }
}