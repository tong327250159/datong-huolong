package com.datong.huolong.data

import kotlin.math.pow
import kotlin.math.roundToInt

/** 单门副花色的「暗牌」统计：外面（其他三家 + 未公开底牌）还藏着多少张、多少分 */
data class SuitSecret(
    val suit: String,
    val unseenCards: Int,
    val unseenPoints: Int,
)

/** 外面还攥着的关键大牌，如 大王×2 / 级J×3 */
data class ThreatChip(
    val label: String,
    val count: Int,
    val hot: Boolean,
)

/** 我的手牌结构评估（全部基于自己手牌，不涉及暗牌） */
data class HandShape(
    val cards: Int,
    val trumps: Int,
    /** 手牌里的分牌分（5/10/K） */
    val points: Int,
    /** 同面 3 张的组数 */
    val triples: Int,
    /** 同面 2 张的组数（不含三张） */
    val pairs: Int,
    /** 独立单张的组数 */
    val singles: Int,
    /** 已断门的副花色（不含主花色；断门即可毙牌） */
    val voidSuits: List<String>,
    /** 各副花色（不含主花色）我手里的张数，按 ♠♥♦♣ 顺序 */
    val suitCounts: List<Pair<String, Int>>,
)

/** 0.21.0 记牌器之外的「算牌 AI」结论：只依据公开信息（我的手牌、已出牌、已公开底牌、各家手牌数） */
data class CounterAIInsight(
    val grid: CounterGrid,
    /** 外面还剩多少张主牌（王 + 级 + 2 + 主花色普通牌） */
    val unseenTrumps: Int,
    /** 四门副花色外面还藏着多少张 / 多少分 */
    val suitSecrets: List<SuitSecret>,
    /** 外面还有剩余的大牌（大王/小王/级/2/A） */
    val threats: List<ThreatChip>,
    val shape: HandShape,
    /** 2~4 条可直接展示的算牌建议 */
    val tips: List<String>,
)

/**
 * 0.21.0 算牌 AI（纯本地、纯公开信息，不做权威判定）：
 * 在记牌器「还剩几张」的基础上再往前一步——
 * - 四门暗牌分布（哪门外面还藏着分、哪门已干净）；
 * - 外面主牌总数与关键大牌威胁；
 * - 我的手牌结构（主牌、分牌、对子/三张/单张、断门）；
 * - 逐手牌的「被压概率」（超几何近似，口径对齐服务端 autoplay.ts estimateBeatRisk）；
 * - 自动生成 2~4 条出牌建议（盯残局、用断门、避开有分的门、清主）。
 */
object CounterAI {

    private val RANKS_13: List<String> =
        listOf("3", "4", "5", "6", "7", "8", "9", "10", "J", "Q", "K", "A", "2")

    /** 记牌器网格里某一面（花色 + 点数）还剩几张没露面 */
    fun remaining(grid: CounterGrid, suit: String, rank: String): Int {
        if (rank == "BJ") return grid.bigJokers
        if (rank == "SJ") return grid.smallJokers
        val col = CardCounter.SUIT_COLS.indexOf(suit)
        if (col < 0) return 0
        val label = if (rank == grid.level) "级" else rank
        val row = grid.rows.firstOrNull { it.label == label } ?: return 0
        return row.cells.getOrElse(col) { 0 }
    }

    /** 外面还剩多少张主牌：王 + 级牌 + 2 + 主花色列里普通主牌（「级」「2」两行已计入前三项，不重复） */
    fun unseenTrumps(grid: CounterGrid): Int {
        val trumpCol = grid.trumpSuit?.let { CardCounter.SUIT_COLS.indexOf(it) } ?: -1
        var total = grid.bigJokers + grid.smallJokers + grid.levelCards + grid.twos
        if (trumpCol >= 0) {
            total += grid.rows
                .filter { it.label != "级" && it.label != "2" }
                .sumOf { it.cells.getOrElse(trumpCol) { 0 } }
        }
        return total
    }

    /** 四门副花色外面还藏着多少张、多少分（分牌按 5=5、10=10、K=10 计） */
    fun suitSecrets(grid: CounterGrid): List<SuitSecret> =
        CardCounter.SUIT_COLS.mapIndexed { col, suit ->
            var cards = 0
            var points = 0
            for (row in grid.rows) {
                val n = row.cells.getOrElse(col) { 0 }
                if (n <= 0) continue
                val rank = if (row.label == "级") grid.level else row.label
                cards += n
                points += n * CardCounter.pointOf(rank)
            }
            SuitSecret(suit, cards, points)
        }

    /** 外面还有剩余的大牌（大王 / 小王 / 级牌 / 2 / A），供记牌器 AI 区做威胁条 */
    fun threats(grid: CounterGrid): List<ThreatChip> {
        val out = mutableListOf<ThreatChip>()
        if (grid.bigJokers > 0) out += ThreatChip("大王", grid.bigJokers, hot = true)
        if (grid.smallJokers > 0) out += ThreatChip("小王", grid.smallJokers, hot = true)
        if (grid.levelCards > 0) out += ThreatChip("级${grid.level}", grid.levelCards, hot = true)
        if (grid.twos > 0) out += ThreatChip("2", grid.twos, hot = false)
        // 级牌正好是 A 时没有自然 A 行（都算在「级」里），这里查不到自然 A 行就跳过
        val aces = grid.rows.firstOrNull { it.label == "A" }?.cells?.sum() ?: 0
        if (aces > 0) out += ThreatChip("A", aces, hot = false)
        return out
    }

    /** 手牌结构：主牌数、分牌分、三张/对子/单张组数、断门花色、各副花色张数 */
    fun handShape(hand: List<Card>, level: String, trumpSuit: String?): HandShape {
        val trumps = hand.count { isTrumpCard(it, level, trumpSuit) }
        val points = hand.sumOf { CardCounter.pointOf(it.rank) }
        val groups = hand.groupBy { it.suit to it.rank }.values
        val triples = groups.count { it.size >= 3 }
        val pairs = groups.count { it.size == 2 }
        val singles = groups.count { it.size == 1 }
        val suitCounts = mutableListOf<Pair<String, Int>>()
        val voids = mutableListOf<String>()
        for (suit in CardCounter.SUIT_COLS) {
            if (suit == trumpSuit) continue
            val n = hand.count { !isTrumpCard(it, level, trumpSuit) && it.suit == suit }
            suitCounts += suit to n
            if (n == 0) voids += suit
        }
        return HandShape(hand.size, trumps, points, triples, pairs, singles, voids, suitCounts)
    }

    private fun relativeSeatName(mySeat: Int, seat: Int): String = when ((seat - mySeat + 4) % 4) {
        1 -> "下家"
        2 -> "对家"
        3 -> "上家"
        else -> "自己"
    }

    /** 自动生成 2~4 条算牌建议（纯函数、可单测） */
    fun tips(
        grid: CounterGrid,
        shape: HandShape,
        handCounts: List<Int>,
        mySeat: Int,
        level: String,
        trumpSuit: String?,
    ): List<String> {
        val out = mutableListOf<String>()

        // 1. 残局盯人：别家只剩 1~2 张时最要紧
        if (handCounts.size >= 4) {
            val low = (1..3).map { (mySeat + it) % 4 }
                .filter { handCounts.getOrElse(it) { 0 } in 1..2 }
            if (low.isNotEmpty()) {
                val parts = low.joinToString("、") { seat ->
                    "${relativeSeatName(mySeat, seat)}剩${handCounts.getOrElse(seat) { 0 }}张"
                }
                out += "$parts：盯住他们要跟的花色，别把大牌攥死在手里"
            }
        }

        // 2. 主牌 / 断门
        val trumps = shape.trumps
        if (shape.voidSuits.isNotEmpty() && trumps >= 2) {
            out += "已断${shape.voidSuits.joinToString("、") { suitName(it) }}，手里 $trumps 张主牌可伺机毙牌"
        } else if (trumps >= 10) {
            out += "主牌 $trumps 张偏多，拿到牌权可主动清主"
        } else if (trumps <= 2 && shape.cards >= 10) {
            out += "只有 $trumps 张主牌，留意别把主牌白白送掉"
        }

        // 3. 首推出哪门：在我有牌的门里挑「外面藏着分最少」的一门
        val secrets = suitSecrets(grid)
        val mine = shape.suitCounts.filter { it.second > 0 }
        if (mine.isNotEmpty()) {
            val best = mine.minByOrNull { (suit, _) ->
                secrets.firstOrNull { it.suit == suit }?.unseenPoints ?: 0
            }
            if (best != null) {
                val sec = secrets.firstOrNull { it.suit == best.first }
                if (sec != null) {
                    if (sec.unseenPoints == 0) {
                        out += "${suitName(best.first)}外面已无分（还剩 ${sec.unseenCards} 张），可放心出${suitName(best.first)}"
                    } else if (sec.unseenPoints <= 20) {
                        out += "先出${suitName(best.first)}较稳：外面只剩 ${sec.unseenPoints} 分（${sec.unseenCards} 张）"
                    }
                }
            }
        }

        // 4. 大牌威胁 / 清空提示
        val unseenBig = grid.bigJokers + grid.smallJokers + grid.levelCards + grid.twos
        if (unseenBig == 0) {
            out += "外面的王/级牌/2 已清空，你的主牌再无敌手"
        } else if (grid.bigJokers == 0 && grid.smallJokers == 0) {
            out += "大小王已绝张，外面只剩 $unseenBig 张级牌/2（合计 ${unseenTrumps(grid)} 张主牌）"
        } else {
            out += "外面还攥着 ${threats(grid).filter { it.label == "大王" || it.label == "小王" }.joinToString(" ") { "${it.label}×${it.count}" }}，主牌共剩 ${unseenTrumps(grid)} 张"
        }

        return out.take(4)
    }

    fun analyze(
        hand: List<Card>,
        played: List<Card>,
        bottomRevealed: List<Card>,
        level: String,
        trumpSuit: String?,
        handCounts: List<Int> = emptyList(),
        mySeat: Int = 0,
        grid: CounterGrid = CardCounter.compute(hand, played, bottomRevealed, level, trumpSuit),
    ): CounterAIInsight {
        val shape = handShape(hand, level, trumpSuit)
        return CounterAIInsight(
            grid = grid,
            unseenTrumps = unseenTrumps(grid),
            suitSecrets = suitSecrets(grid),
            threats = threats(grid),
            shape = shape,
            tips = tips(grid, shape, handCounts, mySeat, level, trumpSuit),
        )
    }

    /** 从 U 张未知牌里发 slots 张，至少包含 h 张指定牌的概率（超几何近似，逐张相乘） */
    private fun probAtLeast(h: Int, slots: Int, unseen: Int): Double {
        if (h <= 0 || slots <= 0 || unseen <= 0) return 0.0
        val hh = minOf(h, unseen)
        val n = minOf(slots, unseen)
        var pNone = 1.0
        for (i in 0 until n) {
            val numerator = unseen - hh - i
            if (numerator <= 0) return 1.0
            pNone *= numerator.toDouble() / (unseen - i)
        }
        return (1.0 - pNone).coerceIn(0.0, 1.0)
    }

    /**
     * 估算「这手牌当前领先时被还没出牌的对手压过」的概率（0..1）。
     * 口径对齐 server autoplay.ts estimateBeatRisk：同花色更大牌/对子/三张 + 断门毙牌概率。
     * 只用公开信息（记牌器剩余 + 对手张数 slots）。
     */
    fun beatRisk(
        cards: List<Card>,
        leadSuit: String,
        grid: CounterGrid,
        level: String,
        trumpSuit: String?,
        opponentSlots: Int,
    ): Double {
        if (cards.isEmpty() || opponentSlots <= 0) return 0.0
        val key = trickKeyOf(cards, leadSuit, level, trumpSuit)
        if (key.tier == 0) return 0.0
        val size = cards.size
        val pairPlus = size >= 2
        var sameThreat = 0
        var ruffThreat = 0
        var remainingLeadSuit = 0

        fun scan(suit: String, rank: String) {
            val remain = remaining(grid, suit, rank)
            if (remain <= 0) return
            val rep = Card("face-$suit-$rank", 0, suit, rank)
            val trump = isTrumpCard(rep, level, trumpSuit)
            val canFormPattern = !pairPlus || remain >= size
            if (leadSuit != "TRUMP" && !trump && suit == leadSuit) remainingLeadSuit += remain
            if (leadSuit == "TRUMP") {
                if (trump && canFormPattern && trumpValue(rep, level, trumpSuit) > key.value) sameThreat += remain
                return
            }
            if (key.tier == 2) {
                if (trump && canFormPattern && trumpValue(rep, level, trumpSuit) > key.value) sameThreat += remain
                return
            }
            if (!trump) {
                if (suit == leadSuit && canFormPattern && rankValue(rank) > key.value) sameThreat += remain
            } else if (canFormPattern) {
                ruffThreat += remain
            }
        }

        for (suit in CardCounter.SUIT_COLS) for (rank in RANKS_13) scan(suit, rank)
        scan("J", "SJ")
        scan("J", "BJ")

        val unseen = grid.unseenCards
        val pSame = probAtLeast(sameThreat, opponentSlots, unseen)
        var pRuff = 0.0
        if (leadSuit != "TRUMP" && key.tier == 1 && ruffThreat > 0 && unseen > 0) {
            val pHasRuff = probAtLeast(ruffThreat, opponentSlots, unseen)
            val density = remainingLeadSuit.toDouble() / unseen
            val voidChance = ((1.0 - density).pow(maxOf(1, opponentSlots)) * 1.5).coerceIn(0.0, 1.0)
            pRuff = pHasRuff * voidChance
        }
        return (1.0 - (1.0 - pSame) * (1.0 - pRuff)).coerceIn(0.0, 1.0)
    }

    /** 安全度百分比：100 = 外面已无牌能压，0 = 必被压 */
    fun safetyPercent(
        cards: List<Card>,
        leadSuit: String,
        grid: CounterGrid,
        level: String,
        trumpSuit: String?,
        opponentSlots: Int,
    ): Int {
        if (cards.isEmpty()) return 0
        return ((1.0 - beatRisk(cards, leadSuit, grid, level, trumpSuit, opponentSlots)) * 100).roundToInt().coerceIn(0, 100)
    }

    /** 按首张牌推断这手牌首出时的「首家花色」（主牌 → TRUMP）；空牌返回 null */
    fun leadSuitOf(cards: List<Card>, level: String, trumpSuit: String?): String? {
        val first = cards.firstOrNull() ?: return null
        return if (isTrumpCard(first, level, trumpSuit)) "TRUMP" else first.suit
    }

    /** 还没出牌、且不是我队友的两家手里一共还有几张牌（能压我的潜在张数） */
    fun pendingOpponentSlots(handCounts: List<Int>, mySeat: Int, playedSeats: Set<Int>): Int {
        if (handCounts.size < 4) return 0
        val partner = (mySeat + 2) % 4
        var slots = 0
        for (seat in 0..3) {
            if (seat == mySeat || seat == partner || seat in playedSeats) continue
            slots += handCounts.getOrElse(seat) { 0 }
        }
        return slots
    }
}