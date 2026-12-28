package com.datong.huolong.ui

import com.datong.huolong.data.Card
import com.datong.huolong.data.CardCounter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 记牌条 counterCells 纯函数汇总（0.18.0 起 15 格：级牌替换自然点数列，不再重复计数） */
class CounterStripTest {

    private fun card(deck: Int, suit: String, rank: String) = Card("d$deck-$suit-$rank", deck, suit, rank)

    @Test
    fun emptySeen_allCountsAreFullDeck() {
        val grid = CardCounter.compute(hand = emptyList(), played = emptyList(), bottomRevealed = emptyList(), level = "5", trumpSuit = "S")
        val cells = counterCells(grid)
        assertEquals(15, cells.size)
        assertEquals(
            listOf("大王", "小王", "级5", "2", "A", "K", "Q", "J", "10", "9", "8", "7", "6", "4", "3"),
            cells.map { it.label },
        )
        // 三副牌：王各 3，其余每个点数 12；所有格合计必须正好 162 张
        assertEquals(3, cells.first { it.label == "大王" }.count)
        assertEquals(3, cells.first { it.label == "小王" }.count)
        assertEquals(12, cells.first { it.label == "级5" }.count)
        assertEquals(12, cells.first { it.label == "2" }.count)
        assertEquals(12, cells.first { it.label == "A" }.count)
        assertEquals(12, cells.first { it.label == "3" }.count)
        assertEquals(162, cells.sumOf { it.count })
    }

    @Test
    fun seenCards_areSubtractedPerRank() {
        val hand = listOf(
            card(0, "J", "BJ"),            // 一个大王
            card(0, "S", "2"), card(1, "H", "2"), // 两张 2
            card(0, "S", "K"), card(0, "H", "K"), card(0, "D", "K"), card(0, "C", "K"), // 四张 K
            card(0, "S", "5"), card(1, "S", "5"), card(2, "S", "5"), // 三张 5（且 5 为级牌）
        )
        val played = listOf(
            card(1, "J", "BJ"),            // 又一个大王 -> 大王剩 1
            card(2, "D", "10"), card(0, "C", "10"), // 10 剩 10
        )
        val bottom = listOf(card(1, "J", "SJ")) // 底牌公开一个小王 -> 小王剩 2
        val grid = CardCounter.compute(hand = hand, played = played, bottomRevealed = bottom, level = "5", trumpSuit = "S")
        val cells = counterCells(grid).associateBy { it.label }

        assertEquals(1, cells.getValue("大王").count)
        assertEquals(2, cells.getValue("小王").count)
        assertEquals(10, cells.getValue("2").count)
        assertEquals(8, cells.getValue("K").count)
        assertEquals(10, cells.getValue("10").count)
        // 级牌就是 5，只出现一格「级5」，不再重复出现「5」；14 张已见 => 148 张未露面
        assertEquals(9, cells.getValue("级5").count)
        assertFalse(cells.containsKey("5"))
        assertEquals(148, cells.values.sumOf { it.count })
        assertEquals(grid.unseenCards, cells.values.sumOf { it.count })
        // 未涉及的 A 不变
        assertEquals(12, cells.getValue("A").count)
    }

    @Test
    fun levelOtherThanFive_replacesThatRankCell() {
        val grid = CardCounter.compute(hand = emptyList(), played = emptyList(), bottomRevealed = emptyList(), level = "K", trumpSuit = null)
        val cells = counterCells(grid)
        assertEquals(15, cells.size)
        assertEquals(listOf("大王", "小王", "级K", "2", "A", "Q", "J", "10", "9", "8", "7", "6", "5", "4", "3"), cells.map { it.label })
        assertEquals(162, cells.sumOf { it.count })
        assertTrue(cells.first { it.label == "级K" }.point)
    }

    @Test
    fun pointCardsAreFlagged() {
        val grid = CardCounter.compute(hand = emptyList(), played = emptyList(), bottomRevealed = emptyList(), level = "7", trumpSuit = null)
        val cells = counterCells(grid).associateBy { it.label }
        assertTrue(cells.getValue("5").point)
        assertTrue(cells.getValue("10").point)
        assertTrue(cells.getValue("K").point)
        assertTrue(cells.getValue("级7").point)
        assertFalse(cells.getValue("A").point)
        assertFalse(cells.getValue("大王").point)
    }
}