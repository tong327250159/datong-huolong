package com.datong.huolong.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 0.14.0「轮到你出牌」语音降频状态机单测 */
class TurnVoiceGateTest {

    @Test
    fun firstTurnOfRound_speaksOnce() {
        val g = TurnVoiceGate()
        assertTrue(g.onTurnStart())
        g.onTurnEnd(auto = false)
        assertFalse("第二次轮到自己不再播报", g.onTurnStart())
    }

    @Test
    fun afterThreeAutoTimeouts_remindsOnceThenStops() {
        val g = TurnVoiceGate()
        g.onTurnStart()
        g.onTurnEnd(auto = true) // 第 1 次超时/托管
        assertFalse(g.onTurnStart())
        g.onTurnEnd(auto = true) // 2
        assertFalse(g.onTurnStart())
        g.onTurnEnd(auto = true) // 3
        assertTrue("连续 3 次超时后下一回合提醒一次", g.onTurnStart())
        g.onTurnEnd(auto = true) // 仍然超时，第 4 次
        assertFalse("同一串连续超时只提醒一次", g.onTurnStart())
    }

    @Test
    fun manualPlayResetsTimeoutStreak() {
        val g = TurnVoiceGate()
        g.onTurnStart()
        g.onTurnEnd(auto = true)
        g.onTurnStart()
        g.onTurnEnd(auto = true)
        g.onTurnStart()
        g.onTurnEnd(auto = false) // 手动出了一手，连击清零
        g.onTurnEnd(auto = true)
        g.onTurnEnd(auto = true)
        assertFalse("清零后只重新累计 2 次，不够 3 次不提醒", g.onTurnStart())
    }

    @Test
    fun resetStartsNewRound() {
        val g = TurnVoiceGate()
        g.onTurnStart()
        g.onTurnEnd(auto = false)
        g.reset()
        assertTrue("新的一局重新播报第一次", g.onTurnStart())
    }
}