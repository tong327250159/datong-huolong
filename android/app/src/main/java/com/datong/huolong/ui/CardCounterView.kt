package com.datong.huolong.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.datong.huolong.data.CardCounter
import com.datong.huolong.data.CounterAI
import com.datong.huolong.data.CounterAIInsight
import com.datong.huolong.data.CounterGrid
import com.datong.huolong.data.CounterRow
import com.datong.huolong.data.RoomState
import com.datong.huolong.data.UiState
import com.datong.huolong.data.counterLevelLabel
import com.datong.huolong.data.smartHints

/**
 * 记牌器（0.7.0）：学主流棋牌（欢乐斗地主 / JJ / 同城游）的记牌器，只统计公开信息：
 * 未露面 = 162 张 − 我的手牌 − 本局已出牌 − 已公开底牌；界面不参与任何规则判定。
 *
 * 0.21.1 横屏适配：横屏对话框放宽到 780dp 后按可用宽度自动切双栏——左栏是记牌网格（行高收紧到 17dp），
 * 右栏自上而下是「未露面/未见分牌/已露面 + 关键大牌 + AI 算牌 + 脚注」，一屏放下不用来回滚动；
 * 竖屏仍是单栏原顺序。两栏都仍放在对话框的 verticalScroll 里，字体放大时照样能滚到底。
 */
@Composable
internal fun CardCounterContent(room: RoomState, state: UiState) {
    val g = room.game
    val grid = remember(
        state.hand, state.playedCards, state.bottomRevealed, state.bottomCards, g.level, g.trumpSuit,
    ) {
        CardCounter.compute(
            hand = state.hand,
            played = state.playedCards,
            bottomRevealed = if (state.bottomRevealed) state.bottomCards else emptyList(),
            level = g.level,
            trumpSuit = g.trumpSuit,
        )
    }

    // 0.21.0 AI 算牌分析：暗牌分布 / 手牌结构 / 威胁大牌 / 出牌建议（只依据公开信息）
    val insight = remember(
        state.hand, state.playedCards, state.bottomRevealed, state.bottomCards,
        g.level, g.trumpSuit, state.handCounts, room.mySeat, grid,
    ) {
        CounterAI.analyze(
            hand = state.hand,
            played = state.playedCards,
            bottomRevealed = if (state.bottomRevealed) state.bottomCards else emptyList(),
            level = g.level,
            trumpSuit = g.trumpSuit,
            handCounts = state.handCounts,
            mySeat = room.mySeat,
            grid = grid,
        )
    }
    // 轮到我首家出牌时，把智能提示第一条和安全度也算出来展示（「先出什么、被压概率多大」）
    val leadTip = remember(
        state.turn?.seat, state.turn?.trickIndex, state.turn?.leadSuit, state.hand, state.handCounts, grid,
    ) {
        val turn = state.turn
        if (turn != null && turn.seat == room.mySeat && turn.leadSuit == null) {
            val first = smartHints(state.hand, null, null, g.level, g.trumpSuit).firstOrNull()
            val picked = if (first == null) emptyList() else state.hand.filter { it.id in first.ids }
            val suit = CounterAI.leadSuitOf(picked, g.level, g.trumpSuit)
            if (first != null && suit != null) {
                val slots = CounterAI.pendingOpponentSlots(state.handCounts, room.mySeat, emptySet())
                val safety = CounterAI.safetyPercent(picked, suit, grid, g.level, g.trumpSuit, slots)
                val names = picked.joinToString(" ") { if (it.rank == "BJ") "大王" else if (it.rank == "SJ") "小王" else "${suitCn(it.suit)}${it.rank}" }
                "建议首出 $names（${first.label} · 安全度 $safety%）"
            } else {
                null
            }
        } else {
            null
        }
    }

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth >= 520.dp) {
            // 横屏 / 平板宽屏：双栏。左栏只放网格（高度最大头），其余信息全放右栏，尽量一屏放下
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(
                    modifier = Modifier.weight(0.9f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    CounterGridBlock(grid, dense = true)
                }
                Column(
                    modifier = Modifier.weight(1.1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    CounterStatsRow(grid)
                    CounterKeyRow(grid)
                    CounterAISection(insight, leadTip)
                    CounterFootnote(grid, state)
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                CounterStatsRow(grid)
                CounterKeyRow(grid)
                CounterGridBlock(grid, dense = false)
                CounterAISection(insight, leadTip)
                CounterFootnote(grid, state)
            }
        }
    }
}

/** 三格汇总：未露面 / 未见分牌 / 已露面 */
@Composable
private fun CounterStatsRow(grid: CounterGrid) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        StatTile("未露面", "${grid.unseenCards} 张", Modifier.weight(1f))
        StatTile(
            label = "未见分牌",
            value = "${grid.unseenPoints} 分 · ${grid.unseenPointCards} 张",
            modifier = Modifier.weight(1f),
            accent = grid.unseenPoints > 0,
            valueSize = 12.5f,
        )
        StatTile("已露面", "${grid.seenCards} 张", Modifier.weight(1f))
    }
}

/** 关键大牌剩余：大王 / 小王 / 级牌 / 2 */
@Composable
private fun CounterKeyRow(grid: CounterGrid) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        KeyChip("大王", grid.bigJokers, Modifier.weight(1f), hot = true)
        KeyChip("小王", grid.smallJokers, Modifier.weight(1f), hot = true)
        KeyChip(counterLevelLabel(grid.level), grid.levelCards, Modifier.weight(1f), hot = true)
        KeyChip("2", grid.twos, Modifier.weight(1f))
    }
}

/**
 * 记牌网格（0.20.2 重排）：行 = 级X / 2 / A→3（级牌替换同点数自然行，不再重复），列 = 黑/红/方/梅（主花色列高亮）。
 * 行高用 heightIn(min=20.dp) 随字体缩放自适应，明确写 lineHeight / maxLines / softWrap，避免点数与「级牌」行文字被固定高度裁切或上下叠字。
 * 0.21.1：dense=true（横屏双栏）时行高收紧到 17dp、行距 1.5dp，14 行网格约 270dp 高，矮屏也能整屏可见。
 */
@Composable
private fun CounterGridBlock(grid: CounterGrid, dense: Boolean) {
    val rowMinH = if (dense) 17.dp else 20.dp
    val rowGap = if (dense) 1.5.dp else 2.dp
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Column(verticalArrangement = Arrangement.spacedBy(rowGap)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Box(
                    modifier = Modifier.width(42.dp).heightIn(min = rowMinH),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "点数",
                        fontSize = 9.5.sp,
                        lineHeight = 12.sp,
                        color = HuolongPalette.Muted,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                CardCounter.SUIT_COLS.forEach { suit ->
                    val isTrump = suit == grid.trumpSuit
                    Box(
                        modifier = Modifier
                            .width(36.dp)
                            .heightIn(min = rowMinH)
                            .clip(RoundedCornerShape(5.dp))
                            .background(if (isTrump) HuolongPalette.Gold.copy(alpha = 0.22f) else HuolongPalette.PanelSoft)
                            .border(
                                0.8.dp,
                                if (isTrump) HuolongPalette.Gold else HuolongPalette.PanelBorder.copy(alpha = 0.5f),
                                RoundedCornerShape(5.dp),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        // 0.18.0：中文单字表头，避开安卓 ♠/♣ 被渲染成黑色 emoji 在深底上看不见的问题
                        Text(
                            text = if (isTrump) "主${suitCn(suit)}" else suitCn(suit),
                            fontSize = 10.sp,
                            lineHeight = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isTrump) HuolongPalette.GoldBright else suitTint(suit),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
            grid.rows.forEach { row ->
                CounterRowView(row, grid, minH = rowMinH)
            }
        }
    }
}

@Composable
private fun CounterFootnote(grid: CounterGrid, state: UiState) {
    Text(
        text = buildString {
            append("列：黑/红/方/梅，金底为主花色列；「${counterLevelLabel(grid.level)}」一行就是当前级牌的全部 4 门剩余张数，不再另列自然点数行。")
            append("未露面 = 162 − 手牌 − 已出牌 − 已公开底牌")
            if (!state.bottomRevealed) append("（底牌未公开含 6 张）")
            append("；金色为 5/10/K 分牌。")
        },
        fontSize = 9.5.sp,
        lineHeight = 13.sp,
        maxLines = 4,
        color = HuolongPalette.Muted,
    )
}

/**
 * 0.21.0 记牌器里的「AI 算牌」区：
 * - 四门暗牌分布（外面还藏着多少分 / 多少张，决定先出哪门）；
 * - 手牌结构（主牌、分牌、对子/三张/单张、断门）；
 * - 威胁大牌条（大王/小王/级牌/2/A 剩余）与外面主牌总数；
 * - 2~4 条算牌建议。
 */
@Composable
private fun CounterAISection(insight: CounterAIInsight, leadTip: String? = null) {
    val cardShape = RoundedCornerShape(10.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(HuolongPalette.PanelSoft)
            .border(0.9.dp, HuolongPalette.Gold.copy(alpha = 0.38f), cardShape)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "AI 算牌",
                fontSize = 11.5.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                color = HuolongPalette.GoldBright,
            )
            Box(Modifier.weight(1f))
            Text(
                "外面还有 ${insight.unseenTrumps} 张主牌",
                fontSize = 9.5.sp,
                lineHeight = 12.sp,
                color = HuolongPalette.Cream.copy(alpha = 0.85f),
                maxLines = 1,
                softWrap = false,
            )
        }
        // 四门暗牌分布：外面还藏着多少分、多少张
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            insight.suitSecrets.forEach { sec ->
                val s = RoundedCornerShape(7.dp)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(s)
                        .background(HuolongPalette.PanelDeep.copy(alpha = 0.55f))
                        .border(0.7.dp, HuolongPalette.PanelBorder.copy(alpha = 0.5f), s)
                        .padding(vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        suitCn(sec.suit),
                        fontSize = 9.sp,
                        lineHeight = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = suitTint(sec.suit),
                        maxLines = 1,
                        softWrap = false,
                    )
                    Text(
                        "${sec.unseenPoints}分",
                        fontSize = 11.sp,
                        lineHeight = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (sec.unseenPoints > 0) HuolongPalette.GoldBright else HuolongPalette.Muted.copy(alpha = 0.55f),
                        maxLines = 1,
                        softWrap = false,
                    )
                    Text(
                        "${sec.unseenCards}张",
                        fontSize = 8.5.sp,
                        lineHeight = 10.sp,
                        color = HuolongPalette.Muted,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
        // 手牌结构
        Text(
            text = buildString {
                append("手牌：主${insight.shape.trumps} · 分${insight.shape.points} · 对子${insight.shape.pairs} · 三张${insight.shape.triples} · 单张${insight.shape.singles}")
                if (insight.shape.voidSuits.isNotEmpty()) {
                    append(" · 断${insight.shape.voidSuits.joinToString("、") { suitCn(it) }}门")
                }
            },
            fontSize = 9.5.sp,
            lineHeight = 12.sp,
            color = HuolongPalette.Cream.copy(alpha = 0.9f),
        )
        // 威胁大牌条
        if (insight.threats.isNotEmpty()) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("外面剩", fontSize = 9.sp, lineHeight = 11.sp, color = HuolongPalette.Muted, maxLines = 1, softWrap = false)
                insight.threats.forEach { t ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(if (t.hot) HuolongPalette.Gold.copy(alpha = 0.22f) else HuolongPalette.PanelSoft.copy(alpha = 0.75f))
                            .padding(horizontal = 4.dp, vertical = 0.5.dp),
                    ) {
                        Text(
                            "${t.label}×${t.count}",
                            fontSize = 9.sp,
                            lineHeight = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (t.hot) HuolongPalette.GoldBright else HuolongPalette.Cream,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
        // 算牌建议
        if (insight.tips.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(2.5.dp)) {
                insight.tips.forEach { tip ->
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Box(
                            Modifier
                                .padding(top = 4.dp)
                                .size(4.dp)
                                .clip(RoundedCornerShape(50))
                                .background(HuolongPalette.GoldBright),
                        )
                        Text(
                            text = tip,
                            modifier = Modifier.weight(1f),
                            fontSize = 10.sp,
                            lineHeight = 13.sp,
                            color = HuolongPalette.Cream,
                        )
                    }
                }
            }
        }
        // 智能提示第一条 + 安全度（仅轮到我首家出牌时）
        if (leadTip != null) {
            val s = RoundedCornerShape(7.dp)
            Text(
                text = leadTip,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(s)
                    .background(HuolongPalette.Gold.copy(alpha = 0.25f))
                    .border(0.8.dp, HuolongPalette.Gold.copy(alpha = 0.55f), s)
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                fontSize = 10.sp,
                lineHeight = 13.sp,
                fontWeight = FontWeight.Bold,
                color = HuolongPalette.GoldBright,
            )
        }
    }
}

private fun suitCn(suit: String): String = when (suit) {
    "S" -> "黑"
    "H" -> "红"
    "D" -> "方"
    "C" -> "梅"
    else -> suit
}

private fun suitTint(suit: String): Color = when (suit) {
    "S" -> Color(0xFFEDE7D8)
    "H" -> Color(0xFFFF9184)
    "D" -> Color(0xFFFFC46B)
    "C" -> Color(0xFF9BE0B1)
    else -> HuolongPalette.Cream
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
    valueSize: Float = 14f,
) {
    val shape = RoundedCornerShape(9.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(HuolongPalette.PanelSoft)
            .border(0.9.dp, HuolongPalette.Gold.copy(alpha = 0.35f), shape)
            .padding(horizontal = 6.dp, vertical = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label, fontSize = 9.5.sp, lineHeight = 12.sp, color = HuolongPalette.Muted, maxLines = 1, softWrap = false)
        Text(
            value,
            fontSize = valueSize.sp,
            lineHeight = (valueSize + 3f).sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (accent) HuolongPalette.GoldBright else HuolongPalette.Cream,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun KeyChip(label: String, count: Int, modifier: Modifier = Modifier, hot: Boolean = false) {
    val shape = RoundedCornerShape(9.dp)
    val gone = count <= 0
    val border = when {
        gone -> HuolongPalette.PanelBorder.copy(alpha = 0.5f)
        hot -> HuolongPalette.Gold
        else -> HuolongPalette.Gold.copy(alpha = 0.45f)
    }
    Row(
        modifier = modifier
            .heightIn(min = 25.dp)
            .clip(shape)
            .background(if (gone) HuolongPalette.PanelDeep.copy(alpha = 0.4f) else HuolongPalette.TablePanel)
            .border(0.9.dp, border, shape)
            .padding(horizontal = 2.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Text(
            text = label,
            fontSize = 10.5.sp,
            lineHeight = 13.sp,
            fontWeight = FontWeight.Bold,
            color = if (gone) HuolongPalette.Muted.copy(alpha = 0.55f) else HuolongPalette.Muted,
            maxLines = 1,
            softWrap = false,
        )
        Spacer(Modifier.width(3.dp))
        Text(
            text = if (gone) "绝" else "×$count",
            fontSize = 12.5.sp,
            lineHeight = 15.sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (gone) HuolongPalette.Muted.copy(alpha = 0.55f) else if (hot) HuolongPalette.GoldBright else HuolongPalette.Cream,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun CounterRowView(row: CounterRow, grid: CounterGrid, minH: androidx.compose.ui.unit.Dp = 20.dp) {
    val isLevelRow = row.label == "级"
    val labelText = if (isLevelRow) counterLevelLabel(grid.level) else row.label
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Box(
            modifier = Modifier.width(42.dp).heightIn(min = minH),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = labelText,
                fontSize = if (isLevelRow) 10.5.sp else 11.sp,
                lineHeight = 14.sp,
                fontWeight = if (row.point || isLevelRow) FontWeight.ExtraBold else FontWeight.SemiBold,
                color = if (row.point || isLevelRow) HuolongPalette.GoldBright else HuolongPalette.Cream,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
            )
        }
        CardCounter.SUIT_COLS.forEachIndexed { index, suit ->
            val n = row.cells.getOrElse(index) { 0 }
            val isTrump = suit == grid.trumpSuit
            val shape = RoundedCornerShape(5.dp)
            val bg = when {
                n <= 0 -> HuolongPalette.PanelDeep.copy(alpha = 0.4f)
                row.point -> HuolongPalette.Gold.copy(alpha = 0.22f)
                else -> HuolongPalette.PanelSoft
            }
            val fg = when {
                n <= 0 -> HuolongPalette.Muted.copy(alpha = 0.4f)
                row.point -> HuolongPalette.GoldBright
                else -> HuolongPalette.Cream
            }
            Box(
                modifier = Modifier
                    .width(36.dp)
                    .heightIn(min = minH)
                    .clip(shape)
                    .background(bg)
                    .border(
                        0.8.dp,
                        when {
                            isTrump && n > 0 -> HuolongPalette.Gold.copy(alpha = 0.5f)
                            n <= 0 -> HuolongPalette.PanelBorder.copy(alpha = 0.25f)
                            else -> HuolongPalette.PanelBorder.copy(alpha = 0.5f)
                        },
                        shape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (n <= 0) "0" else "$n",
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = if (n > 0) FontWeight.ExtraBold else FontWeight.Normal,
                    color = fg,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}