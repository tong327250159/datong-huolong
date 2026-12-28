package com.datong.huolong.ui

/**
 * 0.14.0「轮到你出牌」语音降频（纯状态机，单测覆盖）：
 * - 每局第一次轮到自己，只播一次「轮到你出牌」；
 * - 之后如果连续 [streakNeeded] 个自己的回合都是超时/托管自动出牌（没手动出牌），下一回合再提醒一次；
 * - 任意一次手动出牌立刻清零连击；同一段连续超时只提醒一次，避免每回合都念。
 */
class TurnVoiceGate(private val streakNeeded: Int = 3) {
    private var spokenFirst = false
    private var autoStreak = 0
    private var remindedForStreak = false

    /** 新的一局（roundNo 变化）重置 */
    fun reset() {
        spokenFirst = false
        autoStreak = 0
        remindedForStreak = false
    }

    /** 轮到自己时调用：返回 true 才播报 */
    fun onTurnStart(): Boolean {
        if (!spokenFirst) {
            spokenFirst = true
            return true
        }
        if (autoStreak >= streakNeeded && !remindedForStreak) {
            remindedForStreak = true
            return true
        }
        return false
    }

    /** 自己的回合结束时调用：auto=true 表示超时/托管自动出的牌 */
    fun onTurnEnd(auto: Boolean) {
        if (auto) {
            autoStreak += 1
        } else {
            autoStreak = 0
            remindedForStreak = false
        }
    }
}