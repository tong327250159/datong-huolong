package com.datong.huolong.ui

import com.datong.huolong.data.Card
import com.datong.huolong.data.TrickPlay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 0.10.0 牌桌节奏（学 QQ 攉龙「墩停留」）单测 */
class TablePacingTest {

    private fun card(id: String, rank: String = "5", suit: String = "H") = Card(id, 0, suit, rank)
    private fun play(seat: Int, vararg ids: String) =
        TrickPlay(seat, ids.map { card(it) }, false)

    private val lastPlays = listOf(
        play(0, "a"), play(1, "b"), play(2, "c"), play(3, "d"),
    )
    private val newLead = listOf(play(2, "e"))

    @Test
    fun lingerWindow_matchesQqRhythm() {
        // QQ 攉龙一墩清桌前约 2 秒停留；我们取 1.5 秒，与服务端托管快出 1.5 秒同拍
        assertTrue(TRICK_LINGER_MS in 1200L..2000L)
        assertEquals(1500L, TRICK_LINGER_MS)
    }

    @Test
    fun liveTrick_showsLiveTrick_evenWhileLingering() {
        assertEquals(newLead, displayTrick(newLead, lastPlays, lingering = true))
    }

    @Test
    fun emptyTrick_duringLinger_showsLastTrickPlays() {
        assertEquals(lastPlays, displayTrick(emptyList(), lastPlays, lingering = true))
    }

    @Test
    fun emptyTrick_afterLinger_isEmpty() {
        assertEquals(emptyList<TrickPlay>(), displayTrick(emptyList(), lastPlays, lingering = false))
    }

    @Test
    fun lingeringFlag_onlyWhenTrickEmpty() {
        assertTrue(isLingering(emptyList(), true))
        assertFalse(isLingering(emptyList(), false))
        assertFalse(isLingering(newLead, true))
    }

    @Test
    fun leaderBadge_keepsWinnerDuringLinger() {
        assertEquals(2, displayLeader(emptyList(), liveLeader = null, lingering = true, lastWinner = 2))
        assertNull(displayLeader(emptyList(), liveLeader = null, lingering = false, lastWinner = 2))
    }

    @Test
    fun leaderBadge_followsLiveLeaderOnceNewTrickStarts() {
        assertEquals(3, displayLeader(newLead, liveLeader = 3, lingering = true, lastWinner = 2))
    }

    @Test
    fun bonusChip_shownOnWinnerOnlyDuringLinger() {
        assertEquals(15, lingerBonusPoints(emptyList(), lingering = true, lastPoints = 15))
        assertEquals(0, lingerBonusPoints(emptyList(), lingering = true, lastPoints = 0))
        assertEquals(0, lingerBonusPoints(emptyList(), lingering = true, lastPoints = null))
        assertEquals(0, lingerBonusPoints(newLead, lingering = true, lastPoints = 15))
        assertEquals(0, lingerBonusPoints(emptyList(), lingering = false, lastPoints = 15))
    }

    @Test
    fun winnerSeat_onlyDuringLinger() {
        assertEquals(2, lingerWinnerSeat(emptyList(), lingering = true, lastWinner = 2))
        assertNull(lingerWinnerSeat(emptyList(), lingering = false, lastWinner = 2))
        assertNull(lingerWinnerSeat(newLead, lingering = true, lastWinner = 2))
    }

    @Test
    fun deskPoints_useLastTrickDuringLinger() {
        assertEquals(lastPlays, deskPointsTrick(emptyList(), lastPlays, lingering = true))
        assertEquals(emptyList<TrickPlay>(), deskPointsTrick(emptyList(), lastPlays, lingering = false))
    }
}