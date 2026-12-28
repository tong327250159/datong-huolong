package com.datong.huolong.net

import org.json.JSONArray
import org.json.JSONObject

/** 与服务端 PROTOCOL_VERSION 对齐；不一致时服务端直接回 ERR_VERSION */
const val PROTOCOL_VERSION = 1
const val CLIENT_VERSION = "android-0.24.0"

/** 帧类型常量，与服务端 docs/01-通信协议-v1.md（v1.1）逐条对应 */
object T {
    // 握手
    const val HELLO = "hello"
    const val HELLO_OK = "hello.ok"
    const val SESSION_ISSUED = "session.issued"
    const val PING = "ping"
    const val PONG = "pong"

    // 房间
    const val ROOM_CREATE = "room.create"
    const val ROOM_JOIN = "room.join"
    const val ROOM_READY = "room.ready"
    const val ROOM_START = "room.start"
    const val ROOM_KICK = "room.kick"
    /** 房主补位内置机器人（空 data 表示补满空位） */
    const val ROOM_FILL_BOTS = "room.fillBots"
    const val ROOM_DISSOLVE = "room.dissolve"
    const val ROOM_LEAVE = "room.leave"
    const val ROOM_SYNC = "room.sync"
    /** 0.24.0 自由联机：请求 10 张公共牌桌列表 / 无密码直接加入公共牌桌 */
    const val ROOM_PUBLIC_LIST = "room.publicList"
    const val ROOM_JOIN_PUBLIC = "room.joinPublic"
    /** 服务端下行：公共牌桌列表 */
    const val LOBBY_PUBLIC_ROOMS = "lobby.publicRooms"
        const val ROOM_NEXT_ROUND = "room.nextRound"
    /** 显式托管：{auto: true|false} */
    const val ROOM_AUTO = "room.auto"
    /** 0.16.0 房主切换「自动续局」：{on: true|false} */
    const val ROOM_AUTO_NEXT = "room.autoNext"
    /** 0.20.0 房主选择玩法：{mode: "standard"|"fast"}（仅 WAITING/FINISHED 可切） */
    const val ROOM_RULE_MODE = "room.ruleMode"
    const val ROOM_STATE = "room.state"
    const val ROOM_FINISHED = "room.finished"
    const val ROOM_KICKED = "room.kicked"
    const val ROOM_DISSOLVED = "room.dissolved"

    // 对局上行
    const val GAME_DECLARE = "game.declare"
    const val GAME_BURY = "game.bury"
    const val GAME_ZHAIXING = "game.zhaixing"
    const val GAME_ZHAIXING_SKIP = "game.zhaixing.skip"
    const val GAME_PLAY = "game.play"
    const val GAME_CHAT = "game.chat"
    /** 0.23.0 局内语音消息：{mime:"audio/amr", data:"<base64>", durationMs} */
    const val GAME_VOICE = "game.voice"
    /** 0.24.0 四人实时连麦：加入 / 退出 / 40ms 一帧 8kHz PCM16（base64） */
    const val VOICE_LIVE_JOIN = "voice.live.join"
    const val VOICE_LIVE_LEAVE = "voice.live.leave"
    const val VOICE_LIVE_FRAME = "voice.live.frame"

    // 对局下行
    const val GAME_DEALT = "game.dealt"
    const val GAME_DECLARE_WINDOW = "game.declareWindow"
    const val GAME_DECLARED = "game.declared"
    const val GAME_TRUMP_DECIDED = "game.trumpDecided"
    const val GAME_REDEAL = "game.redeal"
    const val GAME_BOTTOM_TAKEN = "game.bottomTaken"
    const val GAME_BURIED = "game.buried"
    const val GAME_BURY_NOTICE = "game.buryNotice"
    const val GAME_ZHAIXING_WINDOW = "game.zhaixingWindow"
    const val GAME_ZHAIXING_SUBMITTED = "game.zhaixingSubmitted"
    const val GAME_ZHAIXING_RESULT = "game.zhaixingResult"
    const val GAME_ZHAIXING_REJECTED = "game.zhaixingRejected"
    const val GAME_TURN = "game.turn"
    const val GAME_PLAYED = "game.played"
    const val GAME_TRICK_END = "game.trickEnd"
    const val GAME_SETTLED = "game.settled"
    const val GAME_SYNC = "game.sync"
    const val GAME_ABORTED = "game.aborted"
    const val GAME_PLAYER_AUTO = "game.playerAuto"

    const val ERROR = "error"
}

/** C→S 信封：{v,type,seq,ts,data}，seq 由客户端单调自增（服务端据此做重放/乱序粗筛） */
fun encodeFrame(type: String, seq: Long, data: JSONObject?): String {
    val root = JSONObject()
    root.put("v", PROTOCOL_VERSION)
    root.put("type", type)
    root.put("seq", seq)
    root.put("ts", System.currentTimeMillis())
    root.put("data", data ?: JSONObject())
    return root.toString()
}

fun JSONObject.putOrNull(key: String, value: Any?): JSONObject {
    if (value == null) put(key, JSONObject.NULL) else put(key, value)
    return this
}

/** 服务端大量字段允许 null（deadline / trumpSuit / currentSeat），必须区分「没有」与「null」 */
fun JSONObject.strOrNull(key: String): String? =
    if (!has(key) || isNull(key)) null else optString(key)

fun JSONObject.intOrNull(key: String): Int? =
    if (!has(key) || isNull(key)) null else optInt(key)

fun JSONObject.longOrNull(key: String): Long? =
    if (!has(key) || isNull(key)) null else optLong(key)

fun JSONObject.boolOr(key: String, fallback: Boolean): Boolean =
    if (!has(key) || isNull(key)) fallback else optBoolean(key)

fun JSONObject.arrayOrEmpty(key: String): JSONArray = optJSONArray(key) ?: JSONArray()

fun JSONArray.strList(): List<String> {
    val out = ArrayList<String>(length())
    for (i in 0 until length()) out.add(optString(i, ""))
    return out
}

fun JSONArray.intList(): List<Int> {
    val out = ArrayList<Int>(length())
    for (i in 0 until length()) out.add(optInt(i, 0))
    return out
}

fun JSONArray.boolList(): List<Boolean> {
    val out = ArrayList<Boolean>(length())
    for (i in 0 until length()) out.add(optBoolean(i, false))
    return out
}
