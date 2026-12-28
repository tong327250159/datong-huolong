package com.datong.huolong.data

/** 记牌器网格的一行：点数标签 + ♠♥♦♣ 四列剩余张数（0..3） */
data class CounterRow(
    val label: String,
    /** 固定按 ♠ ♥ ♦ ♣ 顺序 */
    val cells: List<Int>,
    val point: Boolean = false,
)

/** 记牌器里级牌行的明确标签：把当前级牌点数写出来（如「级4」「级10」「级J」），不再只写笼统的「级」 */
fun counterLevelLabel(level: String): String = "级$level"

/** 记牌器统计结果：只用「自己的手牌 + 本局已出牌 + 已公开底牌」这些公开信息推算 */
data class CounterGrid(
    val level: String,
    val trumpSuit: String?,
    /** 行：级、2、A、K、Q、J、10、9、8、7、6、5、4、3（去掉与「级」重复的自然点数列）；列为 ♠ ♥ ♦ ♣ */
    val rows: List<CounterRow>,
    val bigJokers: Int,
    val smallJokers: Int,
    /** 级牌合计（正级 + 副级） */
    val levelCards: Int,
    /** 2 合计（正 2 + 副 2） */
    val twos: Int,
    /** 还没露面的牌数（其他三家手牌 + 未公开的底牌） */
    val unseenCards: Int,
    /** 还没露面的分牌（5/10/K）总分数 */
    val unseenPoints: Int,
    /** 还没露面的分牌张数 */
    val unseenPointCards: Int,
    /** 已经露面的牌数（我的手牌 + 已出 + 已公开底牌） */
    val seenCards: Int,
)

/**
 * 本地记牌器（纯展示辅助）：
 * 三副牌 162 张里，减去「我手上 + 四家已打出的 + 已公开底牌」，剩下的就是还没露面的牌。
 * 底牌未公开时那 6 张仍在「未露面」里，界面会注明。不做任何规则判定。
 */
object CardCounter {

    const val DECKS = 3
    const val TOTAL_CARDS = 162
    const val TOTAL_POINT_CARDS = 36
    const val TOTAL_POINTS = 300
    val SUIT_COLS: List<String> = listOf("S", "H", "D", "C")
    private val GRID_RANKS: List<String> = listOf("A", "K", "Q", "J", "10", "9", "8", "7", "6", "5", "4", "3")

    fun pointOf(rank: String): Int = when (rank) {
        "5" -> 5
        "10", "K" -> 10
        else -> 0
    }

    fun compute(
        hand: List<Card>,
        played: List<Card>,
        bottomRevealed: List<Card>,
        level: String,
        trumpSuit: String?,
    ): CounterGrid {
        val seen = (hand + played + bottomRevealed).distinctBy { it.id }
        val counts = HashMap<String, Int>()
        for (c in seen) {
            val key = "${c.suit}:${c.rank}"
            counts[key] = (counts.getOrElse(key) { 0 }) + 1
        }
        fun remain(suit: String, rank: String): Int =
            (DECKS - (counts["$suit:$rank"] ?: 0)).coerceIn(0, DECKS)

        // 0.18.0：级牌只占「级」这一行，不再额外再列一个同点数自然行，否则记牌器合计会重复加 12 张。
        val rows = buildList {
            add(CounterRow("级", SUIT_COLS.map { remain(it, level) }, point = pointOf(level) > 0))
            if (level != "2") add(CounterRow("2", SUIT_COLS.map { remain(it, "2") }))
            GRID_RANKS.filter { it != level }.forEach { rank ->
                add(CounterRow(rank, SUIT_COLS.map { remain(it, rank) }, point = pointOf(rank) > 0))
            }
        }
        val pointCardsSeen = seen.count { pointOf(it.rank) > 0 }
        val pointsSeen = seen.sumOf { pointOf(it.rank) }
        return CounterGrid(
            level = level,
            trumpSuit = trumpSuit,
            rows = rows,
            bigJokers = remain("J", "BJ"),
            smallJokers = remain("J", "SJ"),
            levelCards = SUIT_COLS.sumOf { remain(it, level) },
            twos = SUIT_COLS.sumOf { remain(it, "2") },
            unseenCards = (TOTAL_CARDS - seen.size).coerceAtLeast(0),
            unseenPoints = (TOTAL_POINTS - pointsSeen).coerceAtLeast(0),
            unseenPointCards = (TOTAL_POINT_CARDS - pointCardsSeen).coerceAtLeast(0),
            seenCards = seen.size,
        )
    }
}