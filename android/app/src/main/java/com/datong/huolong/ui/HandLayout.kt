package com.datong.huolong.ui

import kotlin.math.floor

/**
 * 0.11.0 手牌自适应布局（单位 dp）：
 * 根据可用宽度和手牌张数，决定行数、每行张数、单张牌宽高、行内步进与整行宽度。
 *
 * 规则（参考欢乐斗地主 / QQ 扑克的牌面比例）：
 * 1. 牌宽在 [minCardW, maxCardW] 之间尽量放大，把托盘的横向空间用满；
 * 2. 一行放得下（按最小牌宽算）就单行居中；放不下才拆两行（上下行均分）；
 * 3. 牌宽封顶后若还有余量，用加大行距的方式把整行铺开，但行距不超过 maxGap；
 * 4. 张数特别多（连最小牌宽都放不下）时保持最小牌宽、行内叠压；叠压超过 14% 才标记 dense（只显示角标）。
 */
data class HandLayout(
    val rows: Int,
    val perRow: Int,
    val cardW: Float,
    val cardH: Float,
    val step: Float,
    val rowWidth: Float,
    val dense: Boolean,
)

/** 扑克牌纵横比（高 / 宽）：63×88mm ≈ 1.40，取 1.42 兼顾牌面可读性 */
const val HAND_CARD_ASPECT = 1.42f

fun handLayout(
    availWidth: Float,
    count: Int,
    minCardW: Float,
    maxCardW: Float,
    gap: Float,
    maxGap: Float = gap,
    aspect: Float = HAND_CARD_ASPECT,
    /**
     * 0.14.0 允许的「扇形微叠压」比例（0 = 旧行为，不叠压）。>0 时：
     * 张数多到铺满宽度也到不了 maxCardW 的情况下，允许每张只压住前一张 [fanOverlap] 比例的牌宽，
     * 把牌面尽量放大到 maxCardW（上限 12%），排得更紧凑（参考欢乐斗地主手牌微叠）。
     */
    fanOverlap: Float = 0f,
    /**
     * 0.17.0：拆成两行时的牌宽封顶（默认等于 maxCardW，不影响旧调用）。
     * 用于「横屏两行封顶 62dp / 竖屏 56dp / 紧凑 38dp」，给牌桌与操作区留出空间。
     */
    twoRowMaxCardW: Float = maxCardW,
): HandLayout {
    if (count <= 0) {
        return HandLayout(0, 0, minCardW, minCardW * aspect, minCardW + gap, 0f, false)
    }
    val avail = availWidth.coerceAtLeast(minCardW)
    val fitMin = floor(((avail + gap) / (minCardW + gap)).toDouble()).toInt().coerceAtLeast(1)
    val rows = if (count <= fitMin) 1 else 2
    val perRow = ((count + rows - 1) / rows).coerceAtLeast(1)
    val rowCap = if (rows == 1) maxCardW.coerceAtLeast(minCardW) else twoRowMaxCardW.coerceIn(minCardW, maxCardW)

    val cw: Float
    val step: Float
    if (perRow <= 1) {
        cw = rowCap
        step = cw + gap
    } else {
        val natural = (avail - gap * (perRow - 1)) / perRow
        if (rows == 1 || natural >= minCardW) {
            val baseCw = natural.coerceIn(minCardW, rowCap)
            val o = fanOverlap.coerceIn(0f, 0.12f)
            val fitByFan = if (o > 0f) avail / (1f + (perRow - 1) * (1f - o)) else 0f
            val fanCw = fitByFan.coerceIn(minCardW, rowCap)
            if (fanCw > baseCw) {
                // 允许微叠压：放大牌面，整行铺满且只轻轻压住前一张的一小条
                cw = fanCw
                val maxStep = fanCw + maxGap.coerceAtLeast(gap)
                step = ((avail - fanCw) / (perRow - 1)).coerceAtMost(maxStep)
            } else {
                cw = baseCw
                val extra = (avail - (cw * perRow + gap * (perRow - 1))) / (perRow - 1)
                val g = (gap + extra.coerceAtLeast(0f)).coerceAtMost(maxGap.coerceAtLeast(gap))
                step = cw + g
            }
        } else {
            // 牌太多：允许微叠压时把牌面放大到「刚好压 o 比例」的最大宽度（不放开到超过 maxCardW），
            // 否则保持最小牌宽、行内叠压
            val o = fanOverlap.coerceIn(0f, 0.12f)
            val fitByFan = if (o > 0f) avail / (1f + (perRow - 1) * (1f - o)) else 0f
            if (fitByFan > minCardW) {
                cw = fitByFan.coerceAtMost(rowCap)
                step = (avail - cw) / (perRow - 1)
            } else {
                cw = minCardW
                step = (avail - cw) / (perRow - 1)
            }
        }
    }
    val rowWidth = step * (perRow - 1) + cw
    // 只有叠压超过牌宽 20% 时才切紧凑牌面（只留左上角点数花色，遮挡面积太大）；
    // 0.14.0：牌面改为大同地标主体后，压住右侧 10%~19% 仍能露出完整地标与角标，保持完整牌面更好看
    val dense = step < cw * 0.80f
    return HandLayout(rows, perRow, cw, cw * aspect, step, rowWidth, dense)
}