package com.datong.huolong.data

import org.junit.Assert.assertEquals
import org.junit.Test

class CardCounterTest {

    private fun card(id: String, suit: String, rank: String) = Card(id = id, deck = 0, suit = suit, rank = rank)

    @Test
    fun emptySeen_allCardsRemain() {
        val g = CardCounter.compute(emptyList(), emptyList(), emptyList(), level = "5", trumpSuit = "C")
        assertEquals(3, g.bigJokers)
        assertEquals(3, g.smallJokers)
        assertEquals(12, g.levelCards)
        assertEquals(12, g.twos)
        assertEquals(162, g.unseenCards)
        assertEquals(300, g.unseenPoints)
        assertEquals(36, g.unseenPointCards)
        assertEquals(0, g.seenCards)
        // 级牌行：四门各 3 张；自然 5 行被「级」替换，不再重复出现
        assertEquals(listOf(3, 3, 3, 3), g.rows.first { it.label == "级" }.cells)
        assertEquals(false, g.rows.any { it.label == "5" })
        assertEquals(13, g.rows.size)
        // 13 行（四花色）+ 大小王 合计必须正好等于 162 张
        assertEquals(162, g.rows.sumOf { it.cells.sum() } + g.bigJokers + g.smallJokers)
        // 10 行是分牌
        assertEquals(true, g.rows.first { it.label == "10" }.point)
        // 级牌本身是分牌时也要标金
        val gK = CardCounter.compute(emptyList(), emptyList(), emptyList(), level = "K", trumpSuit = "S")
        assertEquals(true, gK.rows.first { it.label == "级" }.point)
        assertEquals(false, gK.rows.any { it.label == "K" })
        assertEquals(162, gK.rows.sumOf { it.cells.sum() } + gK.bigJokers + gK.smallJokers)
    }

    @Test
    fun handAndPlayedAreDeducted() {
        val hand = listOf(
            card("0-J-BJ", "J", "BJ"),
            card("0-C-5", "C", "5"),
            card("1-C-5", "C", "5"),
        )
        val played = listOf(
            card("0-J-BJ", "J", "BJ"), // 重复 id 只算一次
            card("2-J-SJ", "J", "SJ"),
            card("0-S-K", "S", "K"),
            card("1-H-10", "H", "10"),
        )
        val g = CardCounter.compute(hand, played, emptyList(), level = "5", trumpSuit = "C")
        // 见过的唯一牌：大王1、小王1、♣5×2、♠K×1、♥10×1 = 6 张
        assertEquals(6, g.seenCards)
        assertEquals(156, g.unseenCards)
        assertEquals(2, g.bigJokers)
        assertEquals(2, g.smallJokers)
        // ♣ 列 5 剩 1 张（2 张在手里），其他花色 5 各 3 张；级牌合计少了 2 张；
        // 0.18.0 起级牌 5 只占「级」行，不再重复显示自然 5 行
        val levelRow = g.rows.first { it.label == "级" }
        assertEquals(listOf(3, 3, 3, 1), levelRow.cells)
        assertEquals(false, g.rows.any { it.label == "5" })
        assertEquals(10, g.levelCards)
        assertEquals(156, g.rows.sumOf { it.cells.sum() } + g.bigJokers + g.smallJokers)
        // 分数：300 - (5+5+10+10) = 270；分牌张数 36 - 4 = 32
        assertEquals(270, g.unseenPoints)
        assertEquals(32, g.unseenPointCards)
        assertEquals(listOf(2, 3, 3, 3), g.rows.first { it.label == "K" }.cells)
        assertEquals(listOf(3, 2, 3, 3), g.rows.first { it.label == "10" }.cells)
    }

    @Test
    fun revealedBottomIsAlsoDeducted() {
        val hand = listOf(card("0-S-A", "S", "A"))
        val bottom = listOf(card("2-D-K", "D", "K"))
        val g = CardCounter.compute(hand, emptyList(), bottom, level = "A", trumpSuit = "H")
        assertEquals(2, g.seenCards)
        assertEquals(160, g.unseenCards)
        // 级牌 = A：♠A 已见 1 张；自然 A 行被「级」替换
        assertEquals(listOf(2, 3, 3, 3), g.rows.first { it.label == "级" }.cells)
        assertEquals(false, g.rows.any { it.label == "A" })
        // 底牌 ♦K 已公开：♦ 列 K 剩 2
        assertEquals(listOf(3, 3, 2, 3), g.rows.first { it.label == "K" }.cells)
        assertEquals(290, g.unseenPoints)
        assertEquals(160, g.rows.sumOf { it.cells.sum() } + g.bigJokers + g.smallJokers)
    }

    @Test
    fun levelIsTwo_neverDoubleCounts() {
        val g = CardCounter.compute(emptyList(), emptyList(), emptyList(), level = "2", trumpSuit = "S")
        assertEquals(listOf(3, 3, 3, 3), g.rows.first { it.label == "级" }.cells)
        assertEquals(false, g.rows.any { it.label == "2" })
        assertEquals(162, g.rows.sumOf { it.cells.sum() } + g.bigJokers + g.smallJokers)
    }
}