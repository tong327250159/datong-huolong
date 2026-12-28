package com.datong.huolong.ui

import com.datong.huolong.data.Card
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 0.9.0 起出牌语音播报规则；0.14.0 补全：所有单张/对子/三张都有牌名，跟牌不成牌型报「跟上」，杀/溜优先 */
class AnnounceTest {

    private val level = "3"
    private val trump = "S"

    private fun c(id: String, suit: String, rank: String, deck: Int = 0) = Card(id, deck, suit, rank)
    private fun play(seat: Int, vararg cards: Card) = com.datong.huolong.data.TrickPlay(seat, cards.toList(), false)

    @Test
    fun leadBigJoker_says_BJ() {
        val p = play(0, c("bj0", "J", "BJ", 0))
        assertEquals(VoiceKeys.BJ, announceKey(0, listOf(p), p.cards, level, trump))
    }

    @Test
    fun leadSmallJoker_says_SJ() {
        val p = play(0, c("sj0", "J", "SJ", 0))
        assertEquals(VoiceKeys.SJ, announceKey(0, listOf(p), p.cards, level, trump))
    }

    @Test
    fun leadPairOfTwos_says_P2() {
        val p = play(1, c("h2a", "H", "2", 0), c("h2b", "H", "2", 1))
        assertEquals(VoiceKeys.P2, announceKey(0, listOf(p), p.cards, level, trump))
    }

    @Test
    fun leadTripleSeven_says_TripleSeven() {
        val p = play(2, c("h7a", "H", "7", 0), c("h7b", "H", "7", 1), c("h7c", "H", "7", 2))
        assertEquals("t7", announceKey(0, listOf(p), p.cards, level, trump))
    }

    @Test
    fun leadTripleFace_usesSpokenNames() {
        val ten = listOf(c("x1", "H", "10", 0), c("x2", "H", "10", 1), c("x3", "H", "10", 2))
        assertEquals("t10", announceKey(0, listOf(play(0, *ten.toTypedArray())), ten, level, trump))
        val faces = mapOf(
            "J" to "tjq", "Q" to "tq", "K" to "tk", "A" to "ta", "2" to "t2", "BJ" to "tj",
        )
        faces.forEach { (rank, expect) ->
            val suit = if (rank == "BJ") "J" else "H"
            val cards = listOf(c("x1", suit, rank, 0), c("x2", suit, rank, 1), c("x3", suit, rank, 2))
            assertEquals("rank=$rank", expect, announceKey(0, listOf(play(0, *cards.toTypedArray())), cards, level, trump))
        }
    }

    @Test
    fun leadSingleRanks_alwaysHaveVoice() {
        val expect = mapOf(
            "3" to "s3", "4" to "s4", "5" to "s5", "6" to "s6", "7" to "s7", "8" to "s8",
            "9" to "s9", "10" to "s10", "J" to "sjq", "Q" to "sq", "K" to "sk", "A" to "sa", "2" to "s2",
        )
        expect.forEach { (rank, key) ->
            val p = play(0, c("c$rank", "H", rank, 0))
            assertEquals("single $rank", key, announceKey(0, listOf(p), p.cards, level, trump))
        }
    }

    @Test
    fun leadPairs_alwaysHaveVoice() {
        val expect = mapOf(
            "3" to "p3", "4" to "p4", "5" to "p5", "6" to "p6", "7" to "p7", "8" to "p8",
            "9" to "p9", "10" to "p10", "J" to "pjq", "Q" to "pq", "K" to "pk", "A" to "pa",
        )
        expect.forEach { (rank, key) ->
            val p = play(0, c("a$rank", "H", rank, 0), c("b$rank", "H", rank, 1))
            assertEquals("pair $rank", key, announceKey(0, listOf(p), p.cards, level, trump))
        }
    }

    @Test
    fun followHeartLead_withTrump_says_Kill() {
        val lead = play(0, c("hk", "H", "K", 0))
        // 黑桃是主花色（级牌 3），黑桃 5 是主牌
        val kill = play(1, c("s5", "S", "5", 0))
        val trick = listOf(lead, kill)
        assertEquals(VoiceKeys.KILL, announceKey(1, trick, kill.cards, level, trump))
    }

    @Test
    fun followHeartLead_withJoker_says_Kill() {
        val lead = play(0, c("hk", "H", "K", 0))
        val kill = play(1, c("bj", "J", "BJ", 0))
        val trick = listOf(lead, kill)
        assertEquals(VoiceKeys.KILL, announceKey(1, trick, kill.cards, level, trump))
    }

    @Test
    fun followHeartLead_withOtherSuit_says_Liu() {
        val lead = play(0, c("hk", "H", "K", 0))
        val liu = play(2, c("d7", "D", "7", 0))
        val trick = listOf(lead, liu)
        assertEquals(VoiceKeys.LIU, announceKey(1, trick, liu.cards, level, trump))
    }

    @Test
    fun followHeartLead_withHeartSingle_says_SingleName() {
        val lead = play(0, c("hk", "H", "K", 0))
        val follow = play(1, c("h7", "H", "7", 0))
        val trick = listOf(lead, follow)
        assertEquals("s7", announceKey(1, trick, follow.cards, level, trump))
    }

    @Test
    fun trumpLead_followSingle_says_SingleNameNotLiu() {
        val lead = play(0, c("s5", "S", "5", 0)) // 主牌首出
        val follow = play(1, c("h7", "H", "7", 0)) // 跟不出主牌只能垫副牌，不喊「溜了」
        val trick = listOf(lead, follow)
        assertEquals("s7", announceKey(1, trick, follow.cards, level, trump))
    }

    @Test
    fun followWithMixedFillers_says_Follow() {
        val lead = play(0, c("hk1", "H", "K", 0), c("hk2", "H", "K", 1))
        // 有红桃但凑不成对子：跟住花色但不成牌型（垫两张不同红桃），报「跟上」
        val follow = play(1, c("h4", "H", "4", 0), c("h9", "H", "9", 1))
        val trick = listOf(lead, follow)
        assertEquals(VoiceKeys.FOLLOW, announceKey(1, trick, follow.cards, level, trump))
    }

    @Test
    fun killTakesPriorityOverBigCardName() {
        // 用主牌「对大王」杀红桃对子：只喊「杀了」，不重复喊「对大王」
        val lead = play(0, c("hk1", "H", "K", 0), c("hk2", "H", "K", 1))
        val kill = play(1, c("bj1", "J", "BJ", 0), c("bj2", "J", "BJ", 1))
        val trick = listOf(lead, kill)
        assertEquals(VoiceKeys.KILL, announceKey(1, trick, kill.cards, level, trump))
    }

    @Test
    fun emptyCards_isSilent() {
        assertNull(announceKey(0, emptyList(), emptyList(), level, trump))
    }
}