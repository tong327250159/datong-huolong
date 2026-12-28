package com.datong.huolong.data

/**
 * 客户端展示辅助：手牌排序 + 选牌输入的本地提示文案。
 *
 * 重要边界：
 * - 这里的结果只用于「排序展示」和「按钮能不能点、提示什么文案」，不是权威判定；
 * - 不发帧、不改手牌、不参与算分；
 * - 真正能不能出、谁大谁小、升几级，全部以服务端帧为准；服务端拒绝时回 error 帧，
 *   界面原样弹出原因（ERR_ILLEGAL_PLAY 等）。
 *
 * 口径逐条对照 server/src/game/{trump,follow,pattern,declare}.ts。
 */

/** 埋底张数（对应服务端 rules.table.dealerBurySize） */
const val BURY_COUNT = 6

/** 一次出牌最多张数：单张 / 对子 / 三张 */
const val MAX_PLAY_CARDS = 3

/** 闲家过线分（对应服务端 rules.settle.xianThreshold，仅用于展示；结算帧自带 threshold） */
const val XIAN_THRESHOLD = 120

private val RANK_SEQ = listOf("3", "4", "5", "6", "7", "8", "9", "10", "J", "Q", "K", "A")

/** 副牌点数：3=0 … A=11；王/2 无副牌点，返回 -1 */
fun rankValue(rank: String): Int = RANK_SEQ.indexOf(rank)

/** 2、大小王、级牌、主花色恒为主牌（服务端 trump.ts isTrump） */
fun isTrumpCard(card: Card, level: String, trumpSuit: String?): Boolean {
    if (card.rank == "BJ" || card.rank == "SJ" || card.rank == "2") return true
    if (card.rank == level) return true
    return trumpSuit != null && card.suit == trumpSuit
}

/** 主牌大类权重：大王 7 > 小王 6 > 主级牌 5 > 副级牌 4 > 主2 3 > 副2 2 > 主花色牌 1 */
private fun trumpClassWeight(card: Card, level: String, trumpSuit: String?): Int {
    val inSuit = trumpSuit != null && card.suit == trumpSuit
    return when {
        card.rank == "BJ" -> 7
        card.rank == "SJ" -> 6
        card.rank == level -> if (inSuit) 5 else 4
        card.rank == "2" -> if (inSuit) 3 else 2
        else -> 1
    }
}

private fun suitOrder(suit: String): Int = when (suit) {
    "S" -> 0
    "H" -> 1
    "D" -> 2
    "C" -> 3
    else -> 4
}

/**
 * 手牌排序（纯展示，不改服务端数据）：
 * 主牌在前、从大到小（大王→小王→主级牌→副级牌→主2→副2→主花色 A→3），
 * 副牌在后，按 ♠♥♦♣ 分组、组内 A→3。
 */
fun sortHand(hand: List<Card>, level: String, trumpSuit: String?): List<Card> {
    val cmp = Comparator<Card> { a, b ->
        val ta = isTrumpCard(a, level, trumpSuit)
        val tb = isTrumpCard(b, level, trumpSuit)
        if (ta != tb) return@Comparator if (ta) -1 else 1
        if (ta) {
            val wa = trumpClassWeight(a, level, trumpSuit)
            val wb = trumpClassWeight(b, level, trumpSuit)
            if (wa != wb) return@Comparator wb - wa
            if (wa == 1) {
                val ra = rankValue(a.rank)
                val rb = rankValue(b.rank)
                if (ra != rb) return@Comparator rb - ra
            }
        } else {
            val sa = suitOrder(a.suit)
            val sb = suitOrder(b.suit)
            if (sa != sb) return@Comparator sa - sb
            val ra = rankValue(a.rank)
            val rb = rankValue(b.rank)
            if (ra != rb) return@Comparator rb - ra
        }
        if (a.suit != b.suit) return@Comparator suitOrder(a.suit) - suitOrder(b.suit)
        a.deck - b.deck
    }
    return hand.sortedWith(cmp)
}

// ------------------------------------------------------------------ 牌型

enum class PatternKind { SINGLE, PAIR, TRIPLE, MIXED }

fun patternLabel(kind: PatternKind): String = when (kind) {
    PatternKind.SINGLE -> "单张"
    PatternKind.PAIR -> "对子"
    PatternKind.TRIPLE -> "三张"
    PatternKind.MIXED -> "不成牌型"
}

/** 同点同花色（三副牌最多同面 3 张；王按 rank + J 花色算同面） */
private fun sameFace(cards: List<Card>): Boolean {
    val first = cards.firstOrNull() ?: return false
    return cards.all { it.suit == first.suit && it.rank == first.rank }
}

/** 对应服务端 pattern.ts detectPattern：1 单张；2 同面=对子；3 同面=三张；其余 MIXED */
fun patternOf(cards: List<Card>): PatternKind = when (cards.size) {
    1 -> PatternKind.SINGLE
    2 -> if (sameFace(cards)) PatternKind.PAIR else PatternKind.MIXED
    3 -> if (sameFace(cards)) PatternKind.TRIPLE else PatternKind.MIXED
    else -> PatternKind.MIXED
}

// ------------------------------------------------------------------ 牌型比较（0.21.0，对齐 server/src/game/{trump,trick}.ts）

/** 主牌内部可比较值：大类 7..1 ×100 + 主花色牌的点数细分（同为副级牌/副 2 时一样大） */
fun trumpValue(card: Card, level: String, trumpSuit: String?): Int {
    val weight = trumpClassWeight(card, level, trumpSuit)
    val sub = if (weight == 1) rankValue(card.rank).coerceAtLeast(0) else 0
    return weight * 100 + sub
}

/** 一手牌在本墩里的可比权重：tier 2=主牌，1=首家花色副牌，0=不参与比大小 */
data class TrickKey(val tier: Int, val value: Int) {
    companion object {
        val NONE = TrickKey(0, 0)
    }
}

/** 对齐服务端 trump.ts trickKeyOf：只有与首家牌型相同的牌才参与比大小 */
fun trickKeyOf(cards: List<Card>, leadSuit: String, level: String, trumpSuit: String?): TrickKey {
    if (cards.isEmpty()) return TrickKey.NONE
    val allTrump = cards.all { isTrumpCard(it, level, trumpSuit) }
    if (leadSuit == "TRUMP") {
        return if (allTrump) TrickKey(2, trumpValue(cards.first(), level, trumpSuit)) else TrickKey.NONE
    }
    if (allTrump) return TrickKey(2, trumpValue(cards.first(), level, trumpSuit))
    val sameAsLead = cards.all { !isTrumpCard(it, level, trumpSuit) && it.suit == leadSuit }
    return if (sameAsLead) TrickKey(1, rankValue(cards.first().rank).coerceAtLeast(0)) else TrickKey.NONE
}

/** a 是否大过 b（同级同值不算大：先出者大，对齐服务端 resolveTrick 的严格大于） */
fun beatsTrickKey(a: TrickKey, b: TrickKey): Boolean =
    a.tier > b.tier || (a.tier == b.tier && a.value > b.value)

// ------------------------------------------------------------------ 亮主 / 反主

/**
 * 亮主按钮文案：当前无人亮 → "亮主"；已有人亮 → "反主"。
 * declaredCount 是服务端最近一次亮牌用的大王张数（0 = 还没人亮）。
 */
fun declareActionLabel(declaredCount: Int): String = if (declaredCount == 0) "亮主" else "反主"

/** 返回 null 表示可以提交；否则是提示文案 */
fun declareHint(selected: List<Card>, declaredCount: Int): String? {
    if (selected.isEmpty()) {
        return if (declaredCount == 0) {
            "选 1 张大王亮主；有 2 张可选 2 张反主"
        } else {
            "当前最高 $declaredCount 张大王，需选 ${declaredCount + 1} 张及以上才能反主"
        }
    }
    if (selected.any { it.rank != "BJ" }) return "只有大王能用来亮主/反主"
    if (selected.size <= declaredCount) {
        return "反主需要比当前更多的大王（当前最高 $declaredCount 张）"
    }
    return null
}

/** 0.18.0 发牌亮主：手牌里全部大王，够压过当前最高时一次全亮（同张数后亮不算反主，多亮不吃亏） */
fun autoDeclareCards(hand: List<Card>, declaredCount: Int): List<Card>? {
    val bjs = hand.filter { it.rank == "BJ" }
    return if (bjs.size > declaredCount) bjs else null
}

/** 0.18.0 一键亮主：已手选则按手选校验，未手选但手里大王压得过当前最高也直接可点 */
fun declareReady(hand: List<Card>, selected: List<Card>, declaredCount: Int): Boolean =
    declareHint(selected, declaredCount) == null || (selected.isEmpty() && autoDeclareCards(hand, declaredCount) != null)

/** 0.18.0 最终提交的大王 id：优先手选，其次一键把手里够用的大王全亮 */
fun declareSubmitIds(hand: List<Card>, selected: List<Card>, declaredCount: Int): List<String>? {
    if (declareHint(selected, declaredCount) == null) return selected.map { it.id }
    if (selected.isNotEmpty()) return null
    return autoDeclareCards(hand, declaredCount)?.map { it.id }
}

// ------------------------------------------------------------------ 埋底 / 扣王

/** 埋底能否提交：null = 可以。level=="3" 时速升规则要求 3 个大王全入底：底牌最多埋 3 张分牌（留足非分牌退还大王） */
fun buryBlockReason(selected: List<Card>, level: String? = null): String? {
    if (selected.size != BURY_COUNT) return "已选 ${selected.size}/$BURY_COUNT 张，需正好 $BURY_COUNT 张"
    if (level == "3") {
        val bj = selected.count { it.rank == "BJ" }
        val points = selected.count { it.rank == "5" || it.rank == "10" || it.rank == "K" }
        val returnable = selected.size - bj - points
        val need = (3 - bj).coerceAtLeast(0)
        if (returnable < need) {
            return "打3必须扣3个大王：底牌最多埋3张分牌，需留 $need 张非分牌退还大王（当前 $returnable 张）"
        }
    }
    return null
}

/** 埋底提醒（不阻断提交） */
fun buryWarning(selected: List<Card>, level: String? = null): String? {
    if (level == "3") {
        val bj = selected.count { it.rank == "BJ" }
        return if (bj >= 3) "速升·打3：3 个大王已入底，赢方直接升到 J（3→J）"
        else "速升·打3：全场 3 个大王必须全扣入底（已入底 $bj 个），赢方直接升到 J（3→J）"
    }
    val jokers = selected.count { it.rank == "BJ" }
    return if (jokers > 0) "含 $jokers 张大王：埋底后其他三家会收到提示，并按规则公开底牌" else null
}

/** 扣王能否提交：null = 可以（空选请走「不扣」）；level=="3" 时持王者必须一次把手里全部大王扣出 */
fun kouwangBlockReason(selected: List<Card>, level: String? = null, handBjCount: Int = 0): String? {
    if (selected.any { it.rank != "BJ" }) return "摘星只能扣大王"
    if (level == "3" && handBjCount > 0) {
        return if (selected.size == handBjCount) null
        else "打3必须扣全部 $handBjCount 张大王（已选 ${selected.size} 张）"
    }
    if (selected.isEmpty()) return "选大王扣入底牌，或点「不扣」跳过"
    return null
}

// ------------------------------------------------------------------ 出牌

/**
 * 出牌提示。返回 null = 本地看不出问题（按钮可点）；否则返回不能出/不合规的原因。
 *
 * leadSuit / leadCount 来自 game.turn 帧：本墩还没人出牌时两者为 null（我是首家）。
 * 规则（对照 server/src/game/follow.ts）：
 * 1. 首家只能是单张 / 对子 / 三张；
 * 2. 跟牌张数必须与首家一致；
 * 3. 有首家花色（主牌也算一种"花色"）必须跟；不够则必须把该花色全交出来再补；
 * 4. 断门：可毙、可垫副、也可垫主牌（v1.2 已确认），不要求同牌型。
 */
fun playHint(
    hand: List<Card>,
    selected: List<Card>,
    leadSuit: String?,
    leadCount: Int?,
    level: String,
    trumpSuit: String?,
): String? {
    if (selected.isEmpty()) return "请先选牌（单张 / 对子 / 三张）"
    if (selected.size > MAX_PLAY_CARDS) return "一次最多出 $MAX_PLAY_CARDS 张"

    if (leadSuit == null || leadCount == null) {
        return if (patternOf(selected) == PatternKind.MIXED) {
            "首家出牌只能是单张、对子或三张（同点同花色）"
        } else {
            null
        }
    }

    if (selected.size != leadCount) return "需出 $leadCount 张，已选 ${selected.size} 张"

    if (leadSuit == "TRUMP") {
        val trumpInHand = hand.count { isTrumpCard(it, level, trumpSuit) }
        val trumpChosen = selected.count { isTrumpCard(it, level, trumpSuit) }
        if (trumpInHand >= leadCount) {
            return if (trumpChosen != selected.size) "首家出的是主牌，有主牌必须跟主牌" else null
        }
        return if (trumpChosen != trumpInHand) {
            "主牌不够 $leadCount 张：需把手上 $trumpInHand 张主牌全出，再补其他牌"
        } else {
            null
        }
    }

    val suitInHand = hand.count { !isTrumpCard(it, level, trumpSuit) && it.suit == leadSuit }
    val suitChosen = selected.count { !isTrumpCard(it, level, trumpSuit) && it.suit == leadSuit }
    val name = suitName(leadSuit)
    if (suitInHand >= leadCount) {
        return if (suitChosen != selected.size) "首家出的是${name}，有${name}必须跟${name}" else null
    }
    if (suitInHand > 0) {
        return if (suitChosen != suitInHand) {
            "${name}不够 $leadCount 张：需先出掉手里 $suitInHand 张${name}，再补其他牌"
        } else {
            null
        }
    }
    // 断门：可毙、可垫副、也可垫主牌
    return null
}

// ------------------------------------------------------------------ 选牌即时判断（0.21.0：牌型 + 压牌关系）

enum class PlayRelation { LEAD, BEATS, BELOW, OFF_PATTERN, FOLLOW, INVALID }

data class SelectionAdvice(
    /** 本地看能不能提交（playHint == null） */
    val legal: Boolean,
    val pattern: PatternKind,
    val relation: PlayRelation,
    /** 选中牌里的分牌分（5/10/K） */
    val points: Int,
    /** 适合直接展示的一句话：如「对子 · 压过桌面」「对子 · 压不过」 */
    val summary: String,
    /** 不能出时给玩家的原因（同 playHint） */
    val hint: String?,
)

/**
 * 0.21.0 选牌即时判断：在本地合法性之外，再算「这手牌打出去是压过桌面、压不过还是只能垫牌」。
 * 口径对齐 server trick.ts resolveTrick + trump.ts trickKeyOf：
 * 只有与本墩领先牌同牌型（同为单张/对子/三张）且 trickKey 更大才算压过。
 * winningCards 传本墩当前领先的一手牌（leaderSeat 打出的牌）；拿不到时只报牌型。
 */
fun analyzeSelection(
    hand: List<Card>,
    selected: List<Card>,
    leadSuit: String?,
    leadCount: Int?,
    level: String,
    trumpSuit: String?,
    winningCards: List<Card>? = null,
): SelectionAdvice {
    if (selected.isEmpty()) {
        return SelectionAdvice(false, PatternKind.MIXED, PlayRelation.INVALID, 0, "请先选牌", "请先选牌")
    }
    val hint = playHint(hand, selected, leadSuit, leadCount, level, trumpSuit)
    val legal = hint == null
    val pattern = patternOf(selected)
    val points = selected.sumOf { CardCounter.pointOf(it.rank) }

    if (leadSuit == null || leadCount == null) {
        return if (pattern == PatternKind.MIXED) {
            SelectionAdvice(legal, pattern, PlayRelation.INVALID, points, "不成牌型 · 首家只能出单/对/三张", hint)
        } else {
            SelectionAdvice(legal, pattern, PlayRelation.LEAD, points, "${patternLabel(pattern)} · 首家可出", hint)
        }
    }
    if (!legal) {
        return SelectionAdvice(false, pattern, PlayRelation.INVALID, points, hint ?: "不合规", hint)
    }
    if (winningCards == null || winningCards.isEmpty()) {
        return SelectionAdvice(true, pattern, PlayRelation.FOLLOW, points, "${patternLabel(pattern)} · 可跟牌", null)
    }
    val winPattern = patternOf(winningCards)
    val myKey = trickKeyOf(selected, leadSuit, level, trumpSuit)
    val winKey = trickKeyOf(winningCards, leadSuit, level, trumpSuit)
    if (pattern != winPattern || myKey.tier == 0) {
        return SelectionAdvice(true, pattern, PlayRelation.OFF_PATTERN, points, "${patternLabel(pattern)} · 垫牌（不参与比大小）", null)
    }
    return if (beatsTrickKey(myKey, winKey)) {
        val label = if (myKey.tier == 2 && winKey.tier == 1) "毙过桌面" else "压过桌面"
        SelectionAdvice(true, pattern, PlayRelation.BEATS, points, "${patternLabel(pattern)} · $label", null)
    } else {
        SelectionAdvice(true, pattern, PlayRelation.BELOW, points, "${patternLabel(pattern)} · 压不过", null)
    }
}

// ------------------------------------------------------------------ 提示出牌

/** 提示出牌的“心疼程度”：先垫小副牌、避开分牌与主牌，方便玩家循环挑选 */
private fun hintCost(card: Card, level: String, trumpSuit: String?): Int {
    val point = when (card.rank) {
        "5" -> 5
        "10", "K" -> 10
        else -> 0
    }
    if (isTrumpCard(card, level, trumpSuit)) {
        return 1000 + trumpClassWeight(card, level, trumpSuit) * 100 + point * 10
    }
    return rankValue(card.rank).coerceAtLeast(0) + point * 6
}

private fun <T> combinations(items: List<T>, count: Int, start: Int = 0, prefix: List<T> = emptyList(), out: MutableList<List<T>>) {
    if (prefix.size == count) {
        out.add(prefix)
        return
    }
    if (items.size - start < count - prefix.size) return
    for (i in start until items.size) {
        combinations(items, count, i + 1, prefix + items[i], out)
    }
}

/**
 * 生成一组本地合法候选出牌（不是权威判定，服务端仍会校验）。
 * 规则对齐 playHint 与 server/src/game/follow.ts：
 * - 首家：任意单张 / 同面两张 / 同面三张；
 * - 跟牌：张数必须与首家相同；有首家花色（主牌视为一类）必须跟，不够则全出再补；
 * - 断门：任意同张数组合都可以（可毙、可垫副、也可垫主）。
 * 结果按“省牌优先”（小副牌优先、避开分牌与主牌）排序，UI 用“提示”按钮循环切换。
 */
fun suggestPlays(
    hand: List<Card>,
    leadSuit: String?,
    leadCount: Int?,
    level: String,
    trumpSuit: String?,
): List<List<String>> {
    if (hand.isEmpty()) return emptyList()
    fun costOf(cards: List<Card>): Int = cards.sumOf { hintCost(it, level, trumpSuit) }
    fun ordered(cards: List<Card>): List<Card> = sortHand(cards, level, trumpSuit)

    val results = mutableListOf<List<Card>>()

    if (leadSuit == null || leadCount == null) {
        // 首家：单张全都能出；对子/三张按同面分组
        results.addAll(hand.map { listOf(it) })
        hand.groupBy { it.suit to it.rank }.values.forEach { group ->
            val sorted = ordered(group)
            if (sorted.size >= 2) combinations(sorted, 2, out = results)
            if (sorted.size >= 3) combinations(sorted, 3, out = results)
        }
    } else if (leadCount !in 1..MAX_PLAY_CARDS) {
        return emptyList()
    } else {
        val isTrumpLead = leadSuit == "TRUMP"
        val pool = hand.filter { c ->
            if (isTrumpLead) isTrumpCard(c, level, trumpSuit)
            else !isTrumpCard(c, level, trumpSuit) && c.suit == leadSuit
        }
        if (pool.size >= leadCount) {
            combinations(ordered(pool), leadCount, out = results)
        } else {
            // 必须把该花色全交出来，再从其余牌里补齐
            val poolIds = pool.map { it.id }.toSet()
            val rest = ordered(hand.filter { it.id !in poolIds })
            val need = leadCount - pool.size
            if (need == 0) {
                results.add(pool)
            } else if (rest.size >= need) {
                val fillers = mutableListOf<List<Card>>()
                combinations(rest, need, out = fillers)
                fillers.forEach { results.add(pool + it) }
            }
        }
    }

    // 去重 + 省牌优先排序（同分按牌 id 保证 UI 循环稳定）
    val seen = HashSet<String>()
    return results
        .map { cards -> ordered(cards).map { it.id } }
        .filter { ids -> ids.isNotEmpty() && seen.add(ids.sorted().joinToString(",")) }
        .sortedWith(compareBy<List<String>> { ids ->
            costOf(hand.filter { it.id in ids })
        }.thenBy { it.joinToString(",") })
}

// ------------------------------------------------------------------ 智能提示（0.21.0，牌局感知排序）

enum class HintKind { LEAD, BEAT, RUFF, GUARD, DUMP, DISCARD, FOLLOW }

data class HintCandidate(
    val ids: List<String>,
    /** 一行说明（UI 拼在「提示 i/N · 」后面）：如「对子 · 压过桌面」「单张 · 给队友垫 10 分」 */
    val label: String,
    val kind: HintKind,
)

/** 智能提示需要的公开局面信息（都可从 UiState 拿到，不碰暗牌） */
data class HintContext(
    val mySeat: Int,
    /** 本墩当前领先座位（服务端 currentLeaderSeat）；首家未出时 null */
    val winnerSeat: Int? = null,
    /** 本墩当前领先的一手牌 */
    val winningCards: List<Card>? = null,
    /** 桌面已有分数 */
    val tablePoints: Int = 0,
    val handCounts: List<Int>? = null,
)

private data class ScoredHint(val candidate: HintCandidate, val score: Int, val order: Int)

/** 智能提示最多给多少条：参考成熟棋牌只留最有用的十几手，避免断门时上千个组合来回点 */
const val MAX_SMART_HINTS = 16

/** 拆对子/三张的小惩罚：单张出牌时不先把成组的牌拆散 */
private fun splitPenalty(picked: List<Card>, hand: List<Card>): Int {
    var penalty = 0
    val faces = picked.map { it.suit to it.rank }.distinct()
    for (face in faces) {
        val inHand = hand.count { it.suit == face.first && it.rank == face.second }
        val playing = picked.count { it.suit == face.first && it.rank == face.second }
        if (inHand >= 2 && playing < inHand) penalty += if (inHand >= 3) 6 else 4
    }
    return penalty
}

/**
 * 0.21.0 智能提示：在 suggestPlays 的全部合法候选里按牌局局势重排（参考欢乐斗地主/升级类 AI 的提示逻辑）：
 * - 首家：省牌 + 不拆对子/三张，先给独立小副牌、完整小对子；
 * - 队友领先：优先不抢队友、能给队友垫分（K/10/5）的跟法，抢队友的牌排最后；
 * - 对手领先：先给能压过桌面且代价最小的牌（桌面分越多越舍得用主牌毙），再给垫小牌；
 * - 封顶 MAX_SMART_HINTS 条，第一条就是「最推荐」；没传 context 时退回 suggestPlays 的省牌顺序。
 */
fun smartHints(
    hand: List<Card>,
    leadSuit: String?,
    leadCount: Int?,
    level: String,
    trumpSuit: String?,
    context: HintContext? = null,
): List<HintCandidate> {
    val base = suggestPlays(hand, leadSuit, leadCount, level, trumpSuit)
    if (base.isEmpty()) return emptyList()
    val byId = hand.associateBy { it.id }
    fun cardsOf(ids: List<String>): List<Card> = ids.mapNotNull { byId[it] }

    if (leadSuit == null || leadCount == null) {
        return base.mapIndexed { index, ids ->
            val picked = cardsOf(ids)
            val cost = picked.sumOf { hintCost(it, level, trumpSuit) } + splitPenalty(picked, hand)
            ScoredHint(
                HintCandidate(ids, "${patternLabel(patternOf(picked))} · 首家", HintKind.LEAD),
                -cost,
                index,
            )
        }.sortedWith(compareByDescending<ScoredHint> { it.score }.thenBy { it.order })
            .take(MAX_SMART_HINTS).map { it.candidate }
    }

    val mySeat = context?.mySeat
    val winnerSeat = context?.winnerSeat
    val winningCards = context?.winningCards
    val partner = mySeat?.let { (it + 2) % 4 }
    val partnerWinning = mySeat != null && winnerSeat != null && winnerSeat == partner
    val opponentWinning = mySeat != null && winnerSeat != null && winnerSeat != mySeat && winnerSeat != partner
    val winPattern = winningCards?.takeIf { it.isNotEmpty() }?.let { patternOf(it) }
    val winKey = winningCards?.takeIf { it.isNotEmpty() }?.let { trickKeyOf(it, leadSuit, level, trumpSuit) }
    val tablePts = context?.tablePoints ?: 0

    return base.mapIndexed { index, ids ->
        val picked = cardsOf(ids)
        val pattern = patternOf(picked)
        val cost = picked.sumOf { hintCost(it, level, trumpSuit) }
        val key = trickKeyOf(picked, leadSuit, level, trumpSuit)
        val beats = winKey != null && winPattern != null && pattern == winPattern && beatsTrickKey(key, winKey)
        val ruff = beats && key.tier == 2 && (winKey?.tier ?: 2) < 2
        val pts = picked.sumOf { CardCounter.pointOf(it.rank) }
        val kind: HintKind
        val label: String
        val score: Int
        when {
            partnerWinning && !beats -> {
                kind = if (pts > 0) HintKind.DUMP else HintKind.FOLLOW
                label = if (pts > 0) "${patternLabel(pattern)} · 给队友垫 $pts 分" else "${patternLabel(pattern)} · 跟小牌"
                score = 500 + pts * 50 - cost
            }
            partnerWinning -> {
                kind = HintKind.GUARD
                label = "${patternLabel(pattern)} · 抢了队友的牌"
                score = -1000 - cost
            }
            beats -> {
                kind = if (ruff) HintKind.RUFF else HintKind.BEAT
                label = if (ruff) "${patternLabel(pattern)} · 毙住桌面" else "${patternLabel(pattern)} · 压过桌面"
                score = 900 + tablePts * 35 - cost
            }
            opponentWinning -> {
                kind = HintKind.DISCARD
                label = "${patternLabel(pattern)} · 垫牌（压不过）"
                score = 300 - cost
            }
            else -> {
                kind = HintKind.FOLLOW
                label = if (pts > 0) "${patternLabel(pattern)} · 带 $pts 分" else "${patternLabel(pattern)} · 跟牌"
                score = 300 - cost
            }
        }
        ScoredHint(HintCandidate(ids, label, kind), score, index)
    }.sortedWith(compareByDescending<ScoredHint> { it.score }.thenBy { it.order })
        .take(MAX_SMART_HINTS).map { it.candidate }
}