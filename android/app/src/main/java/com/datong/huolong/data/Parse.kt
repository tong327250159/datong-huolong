package com.datong.huolong.data

import com.datong.huolong.net.arrayOrEmpty
import com.datong.huolong.net.boolList
import com.datong.huolong.net.boolOr
import com.datong.huolong.net.intList
import com.datong.huolong.net.intOrNull
import com.datong.huolong.net.longOrNull
import com.datong.huolong.net.strList
import com.datong.huolong.net.strOrNull
import org.json.JSONArray
import org.json.JSONObject

/**
 * JSON → 数据模型。所有字段都带兜底：服务端某帧少一个可选字段时，
 * 客户端宁可显示"未知"，也不能因为 NullPointerException 白屏。
 */
object Parse {

    fun card(obj: JSONObject): Card = Card(
        id = obj.optString("id", ""),
        deck = obj.optInt("deck", 0),
        suit = obj.optString("suit", "S"),
        rank = obj.optString("rank", "2"),
    )

    fun cards(arr: JSONArray?): List<Card> {
        if (arr == null) return emptyList()
        val out = ArrayList<Card>(arr.length())
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            out.add(card(item))
        }
        return out
    }

    fun seatView(obj: JSONObject): SeatView = SeatView(
        seat = obj.optInt("seat", 0),
        occupied = obj.boolOr("occupied", false),
        nickname = obj.optString("nickname", ""),
        ready = obj.boolOr("ready", false),
        connected = obj.boolOr("connected", true),
        isHost = obj.boolOr("isHost", false),
        autoPlay = obj.boolOr("autoPlay", false),
        handCount = obj.optInt("handCount", 0),
        isBot = obj.boolOr("isBot", false),
    )

    fun gameView(obj: JSONObject?, mySeat: Int): GameView {
        if (obj == null) {
            return GameView(
                roundNo = 0, level = "3", levels = listOf("3", "3"), trumpSuit = null,
                dealerSeat = 0, mySeat = mySeat, myHandCount = 0, handCounts = listOf(0, 0, 0, 0),
                autoPlay = listOf(false, false, false, false), xianPoints = 0, dealerPoints = 0,
                bottomJokers = 0, currentSeat = null, deadline = null, trickIndex = 0,
                scores = listOf(0, 0), matchOver = false, winnerTeam = null,
            )
        }
        val levels = obj.arrayOrEmpty("levels").strList().let {
            if (it.size >= 2) it else listOf("3", "3")
        }
        val scores = obj.arrayOrEmpty("scores").intList().let {
            if (it.size >= 2) it else listOf(0, 0)
        }
        return GameView(
            roundNo = obj.optInt("roundNo", 0),
            level = obj.optString("level", "3"),
            levels = levels,
            trumpSuit = obj.strOrNull("trumpSuit"),
            dealerSeat = obj.optInt("dealerSeat", 0),
            mySeat = obj.optInt("mySeat", mySeat),
            myHandCount = obj.optInt("myHandCount", 0),
            handCounts = obj.arrayOrEmpty("handCounts").intList().let {
                if (it.size >= 4) it else listOf(0, 0, 0, 0)
            },
            autoPlay = obj.arrayOrEmpty("autoPlay").boolList().let {
                if (it.size >= 4) it else listOf(false, false, false, false)
            },
            xianPoints = obj.optInt("xianPoints", 0),
            dealerPoints = obj.optInt("dealerPoints", 0),
            bottomJokers = obj.optInt("bottomJokers", 0),
            bottomRevealed = obj.boolOr("bottomRevealed", false),
            bottomCards = cards(obj.optJSONArray("bottomCards")),
            seatPoints = obj.arrayOrEmpty("seatPoints").intList().let {
                if (it.size >= 4) it else listOf(0, 0, 0, 0)
            },
            currentSeat = obj.intOrNull("currentSeat"),
            deadline = obj.longOrNull("deadline"),
            trickIndex = obj.optInt("trickIndex", 0),
            scores = scores,
            matchOver = obj.boolOr("matchOver", false),
            winnerTeam = obj.intOrNull("winnerTeam"),
        )
    }

    fun roomState(obj: JSONObject): RoomState {
        val mySeat = obj.optInt("mySeat", 0)
        val seats = ArrayList<SeatView>(4)
        val arr = obj.optJSONArray("seats")
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                seats.add(seatView(item))
            }
        }
        return RoomState(
            roomCode = obj.optString("roomCode", ""),
            phase = obj.optString("phase", "WAITING"),
            hostSeat = obj.optInt("hostSeat", 0),
            mySeat = mySeat,
            roundNo = obj.optInt("round", 0),
            ruleset = obj.optString("ruleset", ""),
            configVersion = obj.optString("configVersion", ""),
            seats = seats,
            game = gameView(obj.optJSONObject("game"), mySeat),
            ruleMode = obj.optString("ruleMode", "fast"),
            autoNext = obj.boolOr("autoNext", false),
            readyDeadline = obj.longOrNull("readyDeadline"),
            autoNextDeadline = obj.longOrNull("autoNextDeadline"),
            isPublic = obj.boolOr("public", false),
            publicName = obj.optString("publicName", ""),
            liveSeats = obj.arrayOrEmpty("liveSeats").intList(),
        )
    }

    /** 0.24.0 公共牌桌列表 */
    fun publicRooms(arr: JSONArray?): List<PublicRoomInfo> {
        if (arr == null) return emptyList()
        val out = ArrayList<PublicRoomInfo>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(
                PublicRoomInfo(
                    roomCode = o.optString("roomCode", ""),
                    name = o.optString("name", "自由牌桌"),
                    occupied = o.optInt("occupied", 0),
                    maxPlayers = o.optInt("maxPlayers", 4),
                    phase = o.optString("phase", "WAITING"),
                    joinable = o.boolOr("joinable", false),
                    inRound = o.boolOr("inRound", false),
                    hostNickname = o.optString("hostNickname", ""),
                ),
            )
        }
        return out
    }
}