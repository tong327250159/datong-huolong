package com.datong.huolong.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 0.21.0 算牌 AI 单测：暗牌分布、外面主牌、威胁大牌、手牌结构、建议与「被压概率」。
 * 全部只依赖公开信息，口径对照 server/src/game/autoplay.ts estimateBeatRisk。
 */
class CounterAITest {

    private val level = "3"
    private val trump = "S"

    private fun c(id: String, suit: String, rank: String, deck: Int = 0) = Card(id, deck, suit, rank)

    private fun sampleHand(): List<Card> = listOf(
        c("s3", "S", "3"), c("h3", "H", "3"), c("bj", "J", "BJ"), c("s4", "S", "4"),
        c("c5", "C", "5"), c("c10", "C", "10"), c("c4", "C", "4"),
        c("h7a", "H", "7"), c("h7b", "H", "7", 1),
        c("d9a", "D", "9"), c("d9b", "D", "9", 1), c("d9c", "D", "9", 2),
    )

    @Test
    fun handShape_counts_trumps_points_groups_and_voids() {
        val shape = CounterAI.handShape(sampleHand(), level, trump)
        // 主牌：S3（主级牌）、H3（副级牌）、BJ、S4（主花色）→ 4 张
        assertEquals(12, shape.cards)
        assertEquals(4, shape.trumps)
        // 分牌：C5=5、C10=10 → 15 分
        assertEquals(15, shape.points)
        assertEquals(1, shape.triples) // D9 三张
        assertEquals(1, shape.pairs) // H7 对子
        // 单张：S3、H3、BJ、S4、C5、C10、C4 → 7（红桃有副牌 H7 对子，不断门）
        assertEquals(7, shape.singles)
        assertEquals(emptyList<String>(), shape.voidSuits)
        // 副花色（不含主花色黑桃）：红桃 2、方块 3、梅花 3
        assertEquals(listOf("H" to 2, "D" to 3, "C" to 3), shape.suitCounts)
    }

    @Test
    fun handShape_detects_void_suit() {
        val hand = listOf(c("s3", "S", "3"), c("h3", "H", "3"), c("bj", "J", "BJ"), c("s4", "S", "4"), c("d4", "D", "4"))
        val shape = CounterAI.handShape(hand, level, trump)
        // 红桃只有级牌 H3（属主牌），梅花一张没有 → 红桃、梅花都断门
        assertEquals(listOf("H", "C"), shape.voidSuits)
    }

    @Test
    fun unseenTrumps_and_threats_count_only_public_info() {
        val hand = sampleHand()
        val grid = CardCounter.compute(hand, emptyList(), emptyList(), level, trump)
        // 三副牌 63 张主牌（王6 + 级12 + 2×12 + 主花色普通牌33），手里 4 张主 → 外面 59 张
        assertEquals(59, CounterAI.unseenTrumps(grid))
        val threats = CounterAI.threats(grid)
        val byLabel = threats.associate { it.label to it.count }
        assertEquals(2, byLabel["大王"]) // 手里 1 张大王
        assertEquals(3, byLabel["小王"])
        assertEquals(10, byLabel["级3"]) // 级牌 12 张，手里 S3 + H3 两张
        assertEquals(12, byLabel["2"])
        assertEquals(12, byLabel["A"])
    }

    @Test
    fun suitSecrets_reports_unseen_points_per_suit() {
        val hand = sampleHand()
        val grid = CardCounter.compute(hand, emptyList(), emptyList(), level, trump)
        val secrets = CounterAI.suitSecrets(grid).associateBy { it.suit }
        // 梅花：C5 剩 2 张(10 分) + C10 剩 2 张(20 分) + K 剩 3 张(30 分) = 60 分
        assertEquals(60, secrets.getValue("C").unseenPoints)
        // 方块：D9 三张全在我手里 → 外面 0 张 9；三副 5/10/K 全在外面 = 75 分
        assertEquals(0, CounterAI.remaining(grid, "D", "9"))
        assertEquals(75, secrets.getValue("D").unseenPoints)
    }

    @Test
    fun analyze_produces_tips_for_void_and_safe_suit() {
        val hand = listOf(
            c("s3", "S", "3"), c("h3", "H", "3"), c("bj", "J", "BJ"), c("s4", "S", "4"),
            c("d4", "D", "4"), c("d6", "D", "6"),
        )
        val insight = CounterAI.analyze(
            hand = hand,
            played = emptyList(),
            bottomRevealed = emptyList(),
            level = level,
            trumpSuit = trump,
            handCounts = listOf(6, 2, 8, 1),
            mySeat = 0,
        )
        assertTrue(insight.tips.isNotEmpty())
        // 残局盯人排第一条：下家剩 2 张、上家剩 1 张
        assertTrue(insight.tips.toString(), insight.tips[0].startsWith("下家剩2张"))
        assertTrue(insight.tips.toString(), insight.tips.any { it.contains("已断红桃") && it.contains("毙牌") })
        assertTrue(insight.tips.size <= 4)
        assertTrue(insight.suitSecrets.size == 4)
    }

    @Test
    fun analyze_without_low_hands_gives_point_and_suit_advice() {
        val hand = listOf(
            c("s3", "S", "3"), c("h3", "H", "3"), c("bj", "J", "BJ"), c("s4", "S", "4"),
            c("c5", "C", "5"), c("c10", "C", "10"), c("c4", "C", "4"),
            c("d9a", "D", "9"), c("d9b", "D", "9", 1), c("d9c", "D", "9", 2),
        )
        val insight = CounterAI.analyze(hand, emptyList(), emptyList(), level, trump, listOf(10, 10, 10, 10), 0)
        assertTrue(insight.tips.toString(), insight.tips.any { it.contains("已断红桃") })
        assertTrue(insight.tips.any { it.contains("大王") || it.contains("主牌") })
    }

    @Test
    fun beatRisk_big_joker_is_safe_and_small_joker_riskier() {
        val emptyGrid = CardCounter.compute(emptyList(), emptyList(), emptyList(), level, trump)
        val bj = listOf(c("bj", "J", "BJ"))
        val sj = listOf(c("sj", "J", "SJ"))
        val s4 = listOf(c("s4", "S", "4"))
        assertEquals(0.0, CounterAI.beatRisk(bj, "TRUMP", emptyGrid, level, trump, 39), 1e-9)
        assertEquals(100, CounterAI.safetyPercent(bj, "TRUMP", emptyGrid, level, trump, 39))
        // 没牌能压时（对手 0 张）风险为 0
        assertEquals(0.0, CounterAI.beatRisk(s4, "TRUMP", emptyGrid, level, trump, 0), 1e-9)
        val riskBj = CounterAI.beatRisk(bj, "TRUMP", emptyGrid, level, trump, 39)
        val riskSj = CounterAI.beatRisk(sj, "TRUMP", emptyGrid, level, trump, 39)
        val riskS4 = CounterAI.beatRisk(s4, "TRUMP", emptyGrid, level, trump, 39)
        assertTrue(riskBj < riskSj)
        assertTrue(riskSj < riskS4)
        assertTrue(riskS4 > 0.5)
        // 公开信息越少、对手张数越少，风险单调不增
        val riskFewer = CounterAI.beatRisk(sj, "TRUMP", emptyGrid, level, trump, 10)
        assertTrue(riskFewer < riskSj)
    }

    @Test
    fun beatRisk_side_suit_pair_beaten_by_bigger_pair_or_trump_pair() {
        val grid = CardCounter.compute(emptyList(), emptyList(), emptyList(), level, trump)
        val pairH5 = listOf(c("h5a", "H", "5"), c("h5b", "H", "5", 1))
        val risk = CounterAI.beatRisk(pairH5, "H", grid, level, trump, 30)
        assertTrue(risk > 0.0 && risk < 1.0)
        // 对子 A 在红桃里已是最大对子 → 风险只剩被主牌对子毙
        val pairHA = listOf(c("haa", "H", "A"), c("hab", "H", "A", 1))
        val riskA = CounterAI.beatRisk(pairHA, "H", grid, level, trump, 30)
        assertTrue(riskA < risk)
        assertFalse(CounterAI.safetyPercent(pairH5, "H", grid, level, trump, 30) == 100)
    }

    @Test
    fun pendingOpponentSlots_skips_partner_me_and_played_seats() {
        val counts = listOf(10, 20, 15, 12)
        assertEquals(32, CounterAI.pendingOpponentSlots(counts, 0, emptySet()))
        assertEquals(12, CounterAI.pendingOpponentSlots(counts, 0, setOf(1)))
        assertEquals(0, CounterAI.pendingOpponentSlots(counts, 0, setOf(1, 3)))
        // mySeat=2 时队友是 0，对手仍是 1、3 → 20+12 = 32
        assertEquals(32, CounterAI.pendingOpponentSlots(counts, 2, emptySet()))
    }
}