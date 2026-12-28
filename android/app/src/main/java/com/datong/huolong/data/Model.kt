package com.datong.huolong.data

/**
 * 客户端数据模型：只镜像服务端下发的字段，不做任何规则推导。
 * 谁大谁小、能不能出、算多少分，全部以服务端帧为准（客户端只做展示）。
 */

data class Card(
    val id: String,
    val deck: Int,
    val suit: String,
    val rank: String,
) {
    val isJoker: Boolean get() = suit == "J" || rank == "BJ" || rank == "SJ"
    val isBigJoker: Boolean get() = rank == "BJ"

    /** 牌面短标签：♠A / 大王 / 小王 */
    val label: String
        get() = when (rank) {
            "BJ" -> "大王"
            "SJ" -> "小王"
            else -> suitText(suit) + rank
        }
}

/** 一墩结算摘要（来自 game.trickEnd 帧），表盘中央提示用 */
data class TrickResult(
    /** 服务端给的序号：已结束的墩数（1 起） */
    val trickIndex: Int,
    val winnerSeat: Int,
    val points: Int,
    val xianTotal: Int,
    val dealerTotal: Int,
    val isLastTrick: Boolean,
    val leadSuit: String?,
    val pattern: String?,
    /** 四家各自累计抓分（按座位），来自 game.trickEnd */
    val seatPoints: List<Int> = listOf(0, 0, 0, 0),
)

/** 速升回退（2026-12-20）：庄家打 J 被闲家 J 抠底（闲家≥120）→ 回 3；打 A 被闲家 A 抠底 → 回 J */
data class LevelRollback(
    val team: Int,
    val from: String,
    val to: String,
    val card: String,
)

/** 速升直达（2026-12-20 修订）：level3-jokers = 打3三王入底赢方直接升J；triple-joker-laodi = 打J/A三王抠底闲家直接升J */
data class LevelPromotion(
    val team: Int,
    val from: String,
    val to: String,
    val trigger: String,
)

/** 一局结算的结构化结果（来自 game.settled 帧，全部是服务端算好的） */
data class Settlement(
    val roundNo: Int,
    /** 闲家墩分（不含抠底） */
    val xianTrick: Int,
    val dealerTrick: Int,
    val laodi: Boolean,
    val bottomPoints: Int,
    val bottomCards: List<Card>,
    val bottomJokers: Int,
    /** 闲家最终得分（含抠底翻倍） */
    val xianFinal: Int,
    val threshold: Int,
    val winnerTeam: Int,
    /** 赢方升几级（0 = 不升级） */
    val upgradeLevels: Int,
    /** normal / zhaixing / none / rollback / fast */
    val upgradeReason: String,
    /** 下一局庄家座位 */
    val nextDealerSeat: Int,
    val levels: List<String>,
    val scores: List<Int>,
    val scoreChanges: List<Int>,
    val matchOver: Boolean,
    val matchWinner: Int?,
    /** 速升回退（仅 upgradeReason == "rollback" 时有值） */
    val rollback: LevelRollback? = null,
    /** 速升直达（仅 upgradeReason == "fast" 时有值） */
    val fastPromotion: LevelPromotion? = null,
)

data class SeatView(
    val seat: Int,
    val occupied: Boolean,
    val nickname: String,
    val ready: Boolean,
    val connected: Boolean,
    val isHost: Boolean,
    val autoPlay: Boolean,
    val handCount: Int,
    /** 服务端内置机器人（自动准备、自动亮主/埋底/出牌） */
    val isBot: Boolean = false,
)

data class GameView(
    val roundNo: Int,
    val level: String,
    val levels: List<String>,
    val trumpSuit: String?,
    val dealerSeat: Int,
    val mySeat: Int,
    val myHandCount: Int,
    val handCounts: List<Int>,
    val autoPlay: List<Boolean>,
    val xianPoints: Int,
    val dealerPoints: Int,
    val bottomJokers: Int,
    /** 有人摘星（大王入底）后底牌对所有人可见 */
    val bottomRevealed: Boolean = false,
    val bottomCards: List<Card> = emptyList(),
    /** 四家各自累计抓分 */
    val seatPoints: List<Int> = listOf(0, 0, 0, 0),
    val currentSeat: Int?,
    val deadline: Long?,
    val trickIndex: Int,
    val scores: List<Int>,
    val matchOver: Boolean,
    /** 0/1 队号（服务端是 TeamId，不是字符串） */
    val winnerTeam: Int?,
)

/** 0.24.0 自由联机：公共牌桌摘要（来自 lobby.publicRooms） */
data class PublicRoomInfo(
    val roomCode: String,
    val name: String,
    val occupied: Int,
    val maxPlayers: Int,
    val phase: String,
    val joinable: Boolean,
    val inRound: Boolean,
    val hostNickname: String = "",
)

data class RoomState(
    val roomCode: String,
    val phase: String,
    val hostSeat: Int,
    val mySeat: Int,
    val roundNo: Int,
    val ruleset: String,
    val configVersion: String,
    val seats: List<SeatView>,
    val game: GameView,
    /** 0.20.0 房主选择的玩法：standard = 原规则；fast = 速升规则（服务端 room.state 下发） */
    val ruleMode: String = "fast",
    /** 0.16.0 房主「自动续局」开关 */
    val autoNext: Boolean = false,
    /** 0.16.0 结算页兜底自动准备的时间戳（服务端毫秒，仅 SETTLING 有值） */
    val readyDeadline: Long? = null,
    /** 0.16.0 自动续局倒计时截止时间戳（服务端毫秒，仅 SETTLING 且开启时有值） */
    val autoNextDeadline: Long? = null,
    /** 0.24.0 公共牌桌（自由联机，无密码、不可解散） */
    val isPublic: Boolean = false,
    val publicName: String = "",
    /** 0.24.0 当前正在实时连麦的座位 */
    val liveSeats: List<Int> = emptyList(),
) {
    fun seat(seat: Int): SeatView? = seats.firstOrNull { it.seat == seat }

    val myTeam: Int get() = mySeat % 2
    val fastLevel: Boolean get() = ruleMode != "standard"
    val allOccupied: Boolean get() = seats.size == 4 && seats.all { it.occupied }
    val allReady: Boolean get() = seats.all { it.occupied && it.ready }
    val inRound: Boolean get() = phase != "WAITING" && phase != "FINISHED"
}

/** 座位 0/2 一队、1/3 一队；相对我的方位：1=下家 2=对家 3=上家 */
fun relativeLabel(mySeat: Int, seat: Int): String = when ((seat - mySeat + 4) % 4) {
    0 -> "我方"
    1 -> "下家"
    2 -> "对家"
    3 -> "上家"
    else -> "座位$seat"
}

fun suitText(suit: String?): String = when (suit) {
    "S" -> "♠"
    "H" -> "♥"
    "D" -> "♦"
    "C" -> "♣"
    "J" -> "王"
    null -> "—"
    else -> suit
}

fun suitName(suit: String?): String = when (suit) {
    "S" -> "黑桃"
    "H" -> "红桃"
    "D" -> "方块"
    "C" -> "梅花"
    "J" -> "王"
    null -> "未定"
    else -> suit
}

fun phaseText(phase: String): String = when (phase) {
    "WAITING" -> "等待开始"
    "DEALING" -> "发牌中"
    "DECLARE" -> "亮主中"
    "BURY" -> "庄家埋底"
    "KOUWANG" -> "扣王（摘星）"
    "PLAYING" -> "出牌中"
    "SETTLING" -> "结算中"
    "FINISHED" -> "本场结束"
    "DISSOLVED" -> "房间已解散"
    else -> phase
}

fun teamName(team: Int): String = if (team == 0) "我方一方" else "对方"