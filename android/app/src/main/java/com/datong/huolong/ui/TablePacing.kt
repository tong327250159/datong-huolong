package com.datong.huolong.ui

import com.datong.huolong.data.TrickPlay

/**
 * 0.10.0 牌桌节奏（对照 QQ 游戏「攉龙」实测）：
 * QQ 攉龙一墩 4 手出完后，牌会在四家面前再停留约 2 秒才清桌，让玩家看清谁「大」、谁抓了多少分。
 * 我们服务端在 game.trickEnd 之后立刻下发下一墩的 game.turn，客户端原本会瞬间清桌，
 * 第 4 张牌一闪而过；这里加一段纯展示层的「墩停留」：停留在上一墩的 4 手牌上，
 * 保留「大」标记，并在赢家牌面上挂「+X 分」金标，直到下一墩有人出牌（机器人 1.5 秒快出）或停留结束。
 */
const val TRICK_LINGER_MS: Long = 1500L

/**
 * 当前应该显示在四家出牌区的牌：
 * - 本墩已经有人出牌 → 显示本墩（新的一手一到就立刻让位，不拖节奏）
 * - 本墩还空着（刚结算完、下一墩没人出）→ 停留期内继续显示上一墩的 4 手
 */
fun displayTrick(trick: List<TrickPlay>, lastTrickPlays: List<TrickPlay>, lingering: Boolean): List<TrickPlay> =
    when {
        trick.isNotEmpty() -> trick
        lingering -> lastTrickPlays
        else -> emptyList()
    }

/** 是否正在展示「上一墩停留」：本墩还没人出牌，且停留期未结束 */
fun isLingering(trick: List<TrickPlay>, lingering: Boolean): Boolean = trick.isEmpty() && lingering

/**
 * 出牌区「大」角标的归属：
 * - 本墩有人出牌 → 用服务端实时最大牌座位 leaderSeat
 * - 停留期 → 用上一墩的赢家座位，赢家的「大」标记跟着保留到清桌
 */
fun displayLeader(trick: List<TrickPlay>, liveLeader: Int?, lingering: Boolean, lastWinner: Int?): Int? =
    if (isLingering(trick, lingering)) lastWinner else liveLeader

/** 停留期挂在上一墩赢家牌面上的「+X 分」（没有分或不在停留期则 0，不显示） */
fun lingerBonusPoints(trick: List<TrickPlay>, lingering: Boolean, lastPoints: Int?): Int =
    if (isLingering(trick, lingering)) lastPoints ?: 0 else 0

/** 停留期赢家座位（用于给赢家牌面挂分标）：不在停留期返回 null */
fun lingerWinnerSeat(trick: List<TrickPlay>, lingering: Boolean, lastWinner: Int?): Int? =
    if (isLingering(trick, lingering)) lastWinner else null

/** 中央「桌面分」在停留期继续显示上一墩的分（下一手一出立即归新墩的桌面分） */
fun deskPointsTrick(trick: List<TrickPlay>, lastTrickPlays: List<TrickPlay>, lingering: Boolean): List<TrickPlay> =
    displayTrick(trick, lastTrickPlays, lingering)