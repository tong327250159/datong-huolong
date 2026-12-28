package com.datong.huolong.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 阶段 5 客户端展示辅助的单测：手牌排序、牌型识别、亮主/埋底/扣王/出牌本地提示。
 * 口径对照 server/src/game/{trump,follow,pattern,declare}.ts；权威判定仍在服务端。
 */
class HandRulesTest {

    private val level = "3"
    private val trump = "S" // 主花色：黑桃

    private fun c(id: String, suit: String, rank: String, deck: Int = 0) = Card(id, deck, suit, rank)

    // ---------------------------------------------------------------- 排序

    @Test
    fun sortHand_ordersTrumpFirstThenOffSuit() {
        val hand = listOf(
            c("h1", "H", "A"),
            c("c1", "C", "5"),
            c("s1", "S", "4"),
            c("bj1", "J", "BJ"),
            c("d1", "D", "K"),
            c("s2", "S", "3"),
            c("h2", "H", "3"),
            c("s3", "S", "2"),
            c("h3", "H", "2"),
            c("s4", "S", "A"),
            c("s5", "S", "K"),
            c("sj1", "J", "SJ"),
        )
        val sorted = sortHand(hand, level, trump).map { it.id }
        assertEquals(
            listOf("bj1", "sj1", "s2", "h2", "s3", "h3", "s4", "s5", "s1", "h1", "d1", "c1"),
            sorted,
        )
    }

    @Test
    fun sortHand_withoutTrumpSuit_doesNotCrash() {
        val hand = listOf(c("ha", "H", "A"), c("s2", "S", "2"), c("h3", "H", "3"), c("c5", "C", "5"))
        assertEquals(hand.size, sortHand(hand, level, null).size)
    }

    // ---------------------------------------------------------------- 牌型

    @Test
    fun patternOf_basic() {
        assertEquals(PatternKind.SINGLE, patternOf(listOf(c("a", "S", "A"))))
        assertEquals(PatternKind.PAIR, patternOf(listOf(c("a", "H", "A"), c("b", "H", "A", 1))))
        assertEquals(
            PatternKind.TRIPLE,
            patternOf(listOf(c("a", "H", "A"), c("b", "H", "A", 1), c("c", "H", "A", 2))),
        )
        assertEquals(PatternKind.MIXED, patternOf(listOf(c("a", "H", "A"), c("b", "D", "A"))))
        assertEquals(
            PatternKind.MIXED,
            patternOf(listOf(c("a", "H", "A"), c("b", "H", "A", 1), c("c", "H", "K"))),
        )
        assertEquals(PatternKind.PAIR, patternOf(listOf(c("a", "J", "BJ"), c("b", "J", "BJ", 1))))
        assertEquals(
            PatternKind.MIXED,
            patternOf(listOf(c("a", "S", "A"), c("b", "S", "A", 1), c("c", "S", "A", 2), c("d", "S", "A"))),
        )
    }

    // ---------------------------------------------------------------- 亮主 / 反主

    @Test
    fun declareHints() {
        val bj1 = c("bj1", "J", "BJ")
        val bj2 = c("bj2", "J", "BJ", 1)
        val bj3 = c("bj3", "J", "BJ", 2)
        val sa = c("sa", "S", "A")
        assertEquals("亮主", declareActionLabel(0))
        assertEquals("反主", declareActionLabel(1))
        assertNotNull(declareHint(emptyList(), 0))
        assertNull(declareHint(listOf(bj1), 0))
        assertNotNull(declareHint(listOf(bj1), 1))
        assertNull(declareHint(listOf(bj1, bj2), 1))
        assertNotNull(declareHint(listOf(bj1, bj2), 2))
        assertNull(declareHint(listOf(bj1, bj2, bj3), 2))
        assertNotNull(declareHint(listOf(sa), 0))
    }

    @Test
    fun declareOneTapNeedsNoPreSelection() {
        val bj1 = c("bj1", "J", "BJ")
        val bj2 = c("bj2", "J", "BJ", 1)
        val bj3 = c("bj3", "J", "BJ", 2)
        val sa = c("sa", "S", "A")
        // 无人亮主：手里有 1 张或 2 张大王，不预选也直接可亮，一次把手里大王全亮
        assertNull(autoDeclareCards(listOf(sa), 0))
        assertEquals(listOf("bj1"), autoDeclareCards(listOf(bj1, sa), 0)?.map { it.id })
        assertEquals(listOf("bj1", "bj2"), autoDeclareCards(listOf(bj1, bj2, sa), 0)?.map { it.id })
        assertTrue(declareReady(listOf(bj1, sa), emptyList(), 0))
        assertFalse(declareReady(listOf(sa), emptyList(), 0))
        assertEquals(listOf("bj1", "bj2"), declareSubmitIds(listOf(bj1, bj2), emptyList(), 0))
        // 别人已亮 1 张：自己只有 1 张不能反，2 张可以直接反主
        assertFalse(declareReady(listOf(bj1), emptyList(), 1))
        assertEquals(listOf("bj1", "bj2"), declareSubmitIds(listOf(bj1, bj2), emptyList(), 1))
        // 手选了 1 张仍按手选提交；无效手选不会偷换成自动组合
        assertEquals(listOf("bj1"), declareSubmitIds(listOf(bj1, bj2), listOf(bj1), 0))
        assertEquals(null, declareSubmitIds(listOf(bj1, bj2), listOf(bj1), 1))
        assertNull(autoDeclareCards(listOf(bj1, bj2, bj3), 3))
    }

    // ---------------------------------------------------------------- 埋底 / 扣王

    @Test
    fun buryAndKouwangHints() {
        val bj1 = c("bj1", "J", "BJ")
        val sa = c("sa", "S", "A")
        assertNotNull(buryBlockReason(List(5) { sa }))
        assertNull(buryBlockReason(List(6) { sa }))
        assertNotNull(buryWarning(listOf(bj1, sa, sa, sa, sa, sa)))
        assertNull(buryWarning(List(6) { sa }))
        assertNotNull(kouwangBlockReason(emptyList()))
        assertNull(kouwangBlockReason(listOf(bj1)))
        assertNotNull(kouwangBlockReason(listOf(sa)))
        // 2026-12-20 速升规则：打 3 埋底最多 3 张分牌；持王者扣王必须扣全部大王
        val h5 = c("h5", "H", "5")
        val h10 = c("h10", "H", "10")
        val hk = c("hk", "H", "K")
        val d5 = c("d5", "D", "5")
        val s3 = c("s3", "S", "3")
        val s4 = c("s4", "S", "4")
        val s6 = c("s6", "S", "6")
        assertNull(buryBlockReason(listOf(h5, h10, hk, s3, s4, s6), "3"))
        assertNotNull(buryBlockReason(listOf(h5, h10, hk, d5, s3, s4), "3"))
        assertNull(buryBlockReason(listOf(h5, h10, hk, d5, s3, s4), "4"))
        assertNotNull(kouwangBlockReason(listOf(bj1), "3", 2))
        assertNull(kouwangBlockReason(listOf(bj1, c("bj2", "J", "BJ")), "3", 2))
        // 0.20.0：打 3 三王入底改为直接升 J（3→J）；原规则不传 level 不限制分牌
        val bj2 = c("bj2", "J", "BJ")
        val bj3 = c("bj3", "J", "BJ")
        assertTrue(buryWarning(listOf(bj1, bj2, bj3, h5, h10, hk), "3")!!.contains("3→J"))
        assertNull(buryBlockReason(listOf(h5, h10, hk, d5, s3, s4), null))
    }

    // ---------------------------------------------------------------- 出牌提示

    @Test
    fun leadHints() {
        val hand = listOf(
            c("ha", "H", "A"), c("c1", "C", "5"), c("s1", "S", "4"), c("bj1", "J", "BJ"),
        )
        val sa = c("sa", "S", "A")
        assertNotNull(playHint(hand, emptyList(), null, null, level, trump))
        assertNull(playHint(hand, listOf(sa), null, null, level, trump))
        assertNull(playHint(hand, listOf(sa, c("sa2", "S", "A", 1)), null, null, level, trump))
        assertNotNull(playHint(hand, listOf(sa, c("c1", "C", "5")), null, null, level, trump))
    }

    @Test
    fun followOffSuit_hints() {
        // 主花色黑桃；红桃 3 是级牌 → 属于主牌，不算红桃副牌
        val hand = listOf(
            c("ha", "H", "A"), c("h4", "H", "4"), c("h3", "H", "3"),
            c("sa", "S", "A"), c("s2", "S", "2"), c("d5", "D", "5"), c("c5", "C", "5"),
        )
        val sa = c("sa", "S", "A")
        val s2 = c("s2", "S", "2")
        assertNotNull(playHint(hand, listOf(sa, s2), "H", 2, level, trump))
        assertNotNull(playHint(hand, listOf(c("ha", "H", "A"), sa), "H", 2, level, trump))
        assertNull(playHint(hand, listOf(c("ha", "H", "A"), c("h4", "H", "4")), "H", 2, level, trump))
        assertNotNull(playHint(hand, listOf(c("ha", "H", "A")), "H", 2, level, trump))
        assertNotNull(playHint(hand, listOf(c("ha", "H", "A"), c("h3", "H", "3")), "H", 2, level, trump))
        assertNotNull(playHint(hand, listOf(c("ha", "H", "A"), c("h4", "H", "4")), "H", 1, level, trump))
        assertNull(playHint(hand, listOf(c("ha", "H", "A")), "H", 1, level, trump))
    }

    @Test
    fun followOffSuit_shortSuitMustExhaust() {
        val hand = listOf(c("ha", "H", "A"), c("d5", "D", "5"), c("s2", "S", "2"), c("c5", "C", "5"))
        assertNull(
            playHint(hand, listOf(c("ha", "H", "A"), c("d5", "D", "5")), "H", 2, level, trump),
        )
        assertNotNull(
            playHint(hand, listOf(c("d5", "D", "5"), c("s2", "S", "2")), "H", 2, level, trump),
        )
    }

    @Test
    fun voidInSuit_allowsRuffOrDiscardIncludingTrump() {
        val hand = listOf(c("ha", "H", "A"), c("d4", "D", "4"), c("s2", "S", "2"), c("bj1", "J", "BJ"))
        assertNull(
            playHint(hand, listOf(c("ha", "H", "A"), c("d4", "D", "4")), "C", 2, level, trump),
        )
        assertNull(
            playHint(hand, listOf(c("ha", "H", "A"), c("s2", "S", "2")), "C", 2, level, trump),
        )
        assertNull(
            playHint(hand, listOf(c("s2", "S", "2"), c("bj1", "J", "BJ")), "C", 2, level, trump),
        )
    }

    @Test
    fun followTrump_hints() {
        val hand = listOf(c("ha", "H", "A"), c("d4", "D", "4"), c("s2", "S", "2"), c("bj1", "J", "BJ"))
        assertNotNull(
            playHint(hand, listOf(c("ha", "H", "A"), c("d4", "D", "4")), "TRUMP", 2, level, trump),
        )
        assertNull(
            playHint(hand, listOf(c("s2", "S", "2"), c("bj1", "J", "BJ")), "TRUMP", 2, level, trump),
        )
        // 主牌够两张：不能用副牌凑
        assertNotNull(
            playHint(hand, listOf(c("s2", "S", "2"), c("ha", "H", "A")), "TRUMP", 2, level, trump),
        )
        // 主牌不够：必须把手上主牌全交出来再补
        val shortTrump = listOf(c("s2", "S", "2"), c("ha", "H", "A"), c("d4", "D", "4"))
        assertNull(
            playHint(shortTrump, listOf(c("s2", "S", "2"), c("ha", "H", "A")), "TRUMP", 2, level, trump),
        )
        assertNotNull(
            playHint(shortTrump, listOf(c("ha", "H", "A"), c("d4", "D", "4")), "TRUMP", 2, level, trump),
        )
    }

    @Test
    fun playHint_withoutTrumpSuit_doesNotCrash() {
        val hand = listOf(c("ha", "H", "A"), c("s2", "S", "2"), c("h3", "H", "3"), c("c5", "C", "5"))
        assertNull(playHint(hand, listOf(c("ha", "H", "A")), "H", 1, level, null))
        assertNotNull(playHint(hand, listOf(c("s2", "S", "2")), "H", 1, level, null))
    }

    // ---------------------------------------------------------------- 提示出牌

    @Test
    fun suggestPlays_leadIncludesSinglesPairsTriples() {
        val hand = listOf(
            c("c5a", "C", "5"), c("c5b", "C", "5", 1),
            c("c8a", "C", "8"), c("c8b", "C", "8", 1), c("c8c", "C", "8", 2),
            c("ha", "H", "A"),
        )
        val plays = suggestPlays(hand, null, null, level, trump)
        // 6 张单张 + 1 个对子(5) + 3 个对子(8) + 1 个三张(8)
        assertEquals(11, plays.size)
        // 每条都必须能通过本地 playHint
        plays.forEach { ids ->
            val picked = hand.filter { it.id in ids }
            assertNull(playHint(hand, picked, null, null, level, trump))
        }
        // 省牌优先：先推荐小副牌单张，不先推荐分牌/主牌
        assertEquals("c8a", plays.first().single())
    }

    @Test
    fun suggestPlays_followSuitFiltersAndRespectsCount() {
        val hand = listOf(
            c("c5", "C", "5"), c("c6", "C", "6"), c("c7", "C", "7"),
            c("ha", "H", "A"), c("sa", "S", "A"),
        )
        // 有 3 张梅花、首家出 2 张梅花 → 只能从梅花里任选 2 张（3 种组合）
        val plays = suggestPlays(hand, "C", 2, level, trump)
        assertEquals(3, plays.size)
        plays.forEach { ids ->
            assertEquals(2, ids.size)
            val picked = hand.filter { it.id in ids }
            assertNull(playHint(hand, picked, "C", 2, level, trump))
        }
        // 选牌循环应稳定去重
        assertEquals(plays.size, plays.map { it.sorted().joinToString(",") }.toSet().size)
    }

    @Test
    fun suggestPlays_shortSuitMustExhaustThenFill() {
        val hand = listOf(
            c("c5", "C", "5"), c("d4", "D", "4"), c("d6", "D", "6"), c("s2", "S", "2"),
        )
        // 梅花只有 1 张、要跟 2 张：必须带 c5，再从其余 3 张里补 1 张 → 3 种
        val plays = suggestPlays(hand, "C", 2, level, trump)
        assertEquals(3, plays.size)
        plays.forEach { ids ->
            val picked = hand.filter { it.id in ids }
            assertNull(playHint(hand, picked, "C", 2, level, trump))
            assert("c5" in ids) { "必须包含唯一梅花 c5" }
        }
    }

    @Test
    fun suggestPlays_voidSuitAllowsAnySameCount() {
        val hand = listOf(c("d4", "D", "4"), c("d6", "D", "6"), c("h9", "H", "9"), c("s2", "S", "2"))
        // 断门：4 选 2 = 6 种都能出（含垫主牌）
        val plays = suggestPlays(hand, "C", 2, level, trump)
        assertEquals(6, plays.size)
        plays.forEach { ids ->
            val picked = hand.filter { it.id in ids }
            assertNull(playHint(hand, picked, "C", 2, level, trump))
        }
    }

    @Test
    fun suggestPlays_followTrumpExhaustsWhenShort() {
        val hand = listOf(c("s2", "S", "2"), c("bj", "J", "BJ"), c("ha", "H", "A"), c("d4", "D", "4"))
        // 主牌 2 张、跟 3 张主：必须两张主都出，再补 1 张副牌 → 2 种
        val plays = suggestPlays(hand, "TRUMP", 3, level, trump)
        assertEquals(2, plays.size)
        plays.forEach { ids ->
            val picked = hand.filter { it.id in ids }
            assertNull(playHint(hand, picked, "TRUMP", 3, level, trump))
            assert("s2" in ids && "bj" in ids) { "必须把手上主牌全出" }
        }
    }

    // ---------------------------------------------------------------- 0.21.0 牌型比较

    @Test
    fun trumpValue_orders_jokers_level_twos_and_suit_cards() {
        // 大王 700 > 小王 600 > 主级牌 500 > 副级牌 400 > 主2 300 > 副2 200 > 主花色牌 100+点数
        assertTrue(trumpValue(c("bj", "J", "BJ"), level, trump) > trumpValue(c("sj", "J", "SJ"), level, trump))
        assertTrue(trumpValue(c("sj", "J", "SJ"), level, trump) > trumpValue(c("s3", "S", "3"), level, trump))
        assertTrue(trumpValue(c("s3", "S", "3"), level, trump) > trumpValue(c("h3", "H", "3"), level, trump))
        assertTrue(trumpValue(c("h3", "H", "3"), level, trump) > trumpValue(c("s2", "S", "2"), level, trump))
        assertTrue(trumpValue(c("s2", "S", "2"), level, trump) > trumpValue(c("d2", "D", "2"), level, trump))
        assertTrue(trumpValue(c("d2", "D", "2"), level, trump) > trumpValue(c("sa", "S", "A"), level, trump))
        assertTrue(trumpValue(c("sa", "S", "A"), level, trump) > trumpValue(c("s4", "S", "4"), level, trump))
        // 同为副级牌一样大
        assertEquals(trumpValue(c("h3", "H", "3"), level, trump), trumpValue(c("c3", "C", "3", 1), level, trump))
    }

    @Test
    fun trickKeyOf_matchesServerTiers() {
        val pairH5 = listOf(c("h5a", "H", "5"), c("h5b", "H", "5", 1))
        val pairH8 = listOf(c("h8a", "H", "8"), c("h8b", "H", "8", 1))
        val pairS4 = listOf(c("s4a", "S", "4"), c("s4b", "S", "4", 1))
        val mixedH = listOf(c("h5a", "H", "5"), c("h6a", "H", "6"))
        val crossSuit = listOf(c("h5a", "H", "5"), c("d5a", "D", "5"))
        // 首家花色副牌对子：tier 1，按点数比
        assertEquals(TrickKey(1, rankValue("5")), trickKeyOf(pairH5, "H", level, trump))
        assertTrue(beatsTrickKey(trickKeyOf(pairH8, "H", level, trump), trickKeyOf(pairH5, "H", level, trump)))
        // 同级同值不算大（先出者大）
        assertFalse(beatsTrickKey(trickKeyOf(pairH5, "H", level, trump), trickKeyOf(pairH5, "H", level, trump)))
        // 主牌对子压副牌对子
        val keyTrump = trickKeyOf(pairS4, "H", level, trump)
        assertEquals(2, keyTrump.tier)
        assertTrue(beatsTrickKey(keyTrump, trickKeyOf(pairH8, "H", level, trump)))
        // 同门不同点虽同属首家花色（tier 1），但牌型 MIXED 由 analyzeSelection / resolveTrick 挡掉；跨门则 tier 0
        assertEquals(1, trickKeyOf(mixedH, "H", level, trump).tier)
        assertEquals(PatternKind.MIXED, patternOf(mixedH))
        assertEquals(0, trickKeyOf(crossSuit, "H", level, trump).tier)
        assertFalse(beatsTrickKey(trickKeyOf(crossSuit, "H", level, trump), trickKeyOf(pairH5, "H", level, trump)))
        // 主牌墩：只能用更大的主牌压
        val keySJ = trickKeyOf(listOf(c("sj", "J", "SJ")), "TRUMP", level, trump)
        assertEquals(2, keySJ.tier)
        assertTrue(beatsTrickKey(keySJ, trickKeyOf(listOf(c("s2", "S", "2")), "TRUMP", level, trump)))
        assertTrue(beatsTrickKey(trickKeyOf(listOf(c("bj", "J", "BJ")), "TRUMP", level, trump), keySJ))
    }

    @Test
    fun analyzeSelection_reports_pattern_and_table_relation() {
        val hand = listOf(
            c("h5a", "H", "5"), c("h5b", "H", "5", 1),
            c("s4a", "S", "4"), c("s4b", "S", "4", 1),
            c("h6a", "H", "6"), c("h7a", "H", "7"),
            c("hj", "J", "BJ"), c("c8", "C", "8"),
        )
        val pairH5 = hand.filter { it.id == "h5a" || it.id == "h5b" }
        val pairH4 = listOf(c("h4a", "H", "4"), c("h4b", "H", "4", 1))
        val pairHK = listOf(c("hka", "H", "K"), c("hkb", "H", "K", 1))
        // 压过桌面
        val beat = analyzeSelection(hand, pairH5, "H", 2, level, trump, pairH4)
        assertTrue(beat.legal)
        assertEquals(PatternKind.PAIR, beat.pattern)
        assertEquals(PlayRelation.BEATS, beat.relation)
        assertTrue(beat.summary.contains("压过桌面"))
        assertEquals(10, beat.points)
        // 压不过（跟牌合法但比不过）
        val below = analyzeSelection(hand, pairH5, "H", 2, level, trump, pairHK)
        assertTrue(below.legal)
        assertEquals(PlayRelation.BELOW, below.relation)
        assertTrue(below.summary.contains("压不过"))
        // 主牌对子毙副牌对子（手里没有方块 → 对方块断门）
        val pairS4 = hand.filter { it.id == "s4a" || it.id == "s4b" }
        val pairDK = listOf(c("dka", "D", "K"), c("dkb", "D", "K", 1))
        val ruff = analyzeSelection(hand, pairS4, "D", 2, level, trump, pairDK)
        assertTrue(ruff.legal)
        assertEquals(PlayRelation.BEATS, ruff.relation)
        assertTrue(ruff.summary.contains("毙过桌面"))
        // 不成牌型的垫牌
        val mixed = hand.filter { it.id == "h6a" || it.id == "h7a" }
        val off = analyzeSelection(hand, mixed, "H", 2, level, trump, pairHK)
        assertTrue(off.legal)
        assertEquals(PatternKind.MIXED, off.pattern)
        assertEquals(PlayRelation.OFF_PATTERN, off.relation)
        assertTrue(off.summary.contains("垫牌"))
        // 首家：对子可出，散牌不成牌型
        assertEquals(PlayRelation.LEAD, analyzeSelection(hand, pairH5, null, null, level, trump).relation)
        val leadMixed = analyzeSelection(hand, mixed, null, null, level, trump)
        assertFalse(leadMixed.legal)
        assertEquals(PlayRelation.INVALID, leadMixed.relation)
        // 不合规（有梅花必须跟梅花却出了红桃）
        val bad = analyzeSelection(hand, hand.filter { it.id == "h5a" }, "C", 1, level, trump, listOf(c("ckt", "C", "K")))
        assertFalse(bad.legal)
        assertEquals(PlayRelation.INVALID, bad.relation)
    }

    // ---------------------------------------------------------------- 0.21.0 智能提示

    @Test
    fun smartHints_prefers_dumping_points_to_partner() {
        val hand = listOf(
            c("c4", "C", "4"), c("c5", "C", "5"), c("c10", "C", "10"),
        )
        val ctx = HintContext(
            mySeat = 0,
            winnerSeat = 2, // 对家（队友）领先，出的是 C K
            winningCards = listOf(c("ck", "C", "K")),
            tablePoints = 10,
            handCounts = listOf(3, 20, 15, 18),
        )
        val hints = smartHints(hand, "C", 1, level, trump, ctx)
        assertEquals(3, hints.size)
        // 队友领先：先垫 10 分，再垫 5 分，最后才是小牌
        assertEquals(listOf("c10"), hints[0].ids)
        assertTrue(hints[0].label.contains("给队友垫 10 分"))
        assertEquals(listOf("c5"), hints[1].ids)
        assertTrue(hints[1].label.contains("给队友垫 5 分"))
        assertEquals(listOf("c4"), hints[2].ids)
    }

    @Test
    fun smartHints_never_overtakes_partner_if_avoidable() {
        val hand = listOf(c("c4", "C", "4"), c("c10", "C", "10"))
        val ctx = HintContext(
            mySeat = 0,
            winnerSeat = 2, // 队友领先，出的是 C 5
            winningCards = listOf(c("c5", "C", "5")),
            tablePoints = 5,
        )
        val hints = smartHints(hand, "C", 1, level, trump, ctx)
        // C10 会反压队友 → 排最后；先给压不过队友的 C4
        assertEquals(listOf("c4"), hints[0].ids)
        assertEquals(listOf("c10"), hints[1].ids)
        assertTrue(hints[1].label.contains("抢了队友"))
    }

    @Test
    fun smartHints_against_opponent_picks_cheapest_beating_play() {
        val hand = listOf(c("c4", "C", "4"), c("c8", "C", "8"), c("c10", "C", "10"))
        val ctx = HintContext(
            mySeat = 0,
            winnerSeat = 1, // 下家（对手）领先，出 C 5
            winningCards = listOf(c("c5", "C", "5")),
            tablePoints = 0,
            handCounts = listOf(3, 20, 18, 15),
        )
        val hints = smartHints(hand, "C", 1, level, trump, ctx)
        // 能压的里挑最省：C8 压过桌面排第一；C10 次之；压不过的 C4 最后
        assertEquals(listOf("c8"), hints[0].ids)
        assertTrue(hints[0].label.contains("压过桌面"))
        assertEquals(listOf("c4"), hints[2].ids)
        assertTrue(hints[2].label.contains("垫牌"))
    }

    @Test
    fun smartHints_ruff_value_depends_on_table_points() {
        // 断门：梅花一张没有；对手出梅花 K 单张；手里只有 D4（副牌）和 S2（主牌）
        val hand = listOf(c("d4", "D", "4"), c("s2", "S", "2"))
        val winning = listOf(c("ck", "C", "K"))
        val cheapTable = HintContext(mySeat = 0, winnerSeat = 1, winningCards = winning, tablePoints = 0)
        val richTable = HintContext(mySeat = 0, winnerSeat = 1, winningCards = winning, tablePoints = 20)
        // 桌面 0 分：先用副牌垫掉，不拿主牌乱毙
        val h0 = smartHints(hand, "C", 1, level, trump, cheapTable)
        assertEquals(listOf("d4"), h0[0].ids)
        assertEquals(listOf("s2"), h0[1].ids)
        assertTrue(h0[1].label.contains("毙住桌面"))
        // 桌面 20 分：值得用主牌毙，毙牌排第一
        val h20 = smartHints(hand, "C", 1, level, trump, richTable)
        assertEquals(listOf("s2"), h20[0].ids)
        assertEquals(listOf("d4"), h20[1].ids)
    }

    @Test
    fun smartHints_lead_keeps_groups_and_caps_result() {
        val hand = listOf(
            c("c5a", "C", "5"), c("c5b", "C", "5", 1),
            c("c9", "C", "9"), c("h7", "H", "7"), c("s2", "S", "2"),
        )
        val hints = smartHints(hand, null, null, level, trump)
        // 先给独立小副牌 h7，不先拆 c5 对子
        assertEquals(listOf("h7"), hints[0].ids)
        assertTrue(hints[0].label.contains("首家"))
        assertTrue(hints.size <= MAX_SMART_HINTS)

        // 20 张互不相同的牌 → 单张候选 20 个，但智能提示封顶 16 条
        val many = listOf("3", "4", "5", "6", "7", "8", "9", "10", "J", "Q", "K", "A")
        val bigHand = mutableListOf<Card>()
        for (r in many.drop(1)) bigHand += c("h$r", "H", r)
        for (r in many.take(8)) bigHand += c("d$r", "D", r)
        assertEquals(19, bigHand.size)
        val capped = smartHints(bigHand, null, null, level, trump)
        assertEquals(MAX_SMART_HINTS, capped.size)
    }
}