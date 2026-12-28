package com.datong.huolong.ui

/**
 * 0.17.0 统一布局分档与尺寸规格（纯 Kotlin，无 Compose 依赖，便于 JVM 单测）。
 *
 * 档位：
 * - V  竖屏标准（宽度 ≥ 380dp 且高度 ≥ 720dp）
 * - VS 竖屏小屏（宽 < 380dp 或高 < 720dp；360×640dp 等）
 * - H  横屏标准（横屏且可用高 ≥ 500dp）
 * - HC 横屏紧凑（横屏且可用高 < 500dp；727×409dp 等）
 * - HL 横屏大屏/平板（横屏且宽 ≥ 1000dp、高 ≥ 600dp；1280×720dp 也归此档，尺寸同 H，仅结算限宽 920dp）
 *
 * 所有布局文件（GameTableScreen / TableCompact / HandLayout / ActionBar）只读这里的分档与尺寸，不再各自写死断点。
 */
enum class TableBucket { V, VS, H, HC, HL }

data class HandMetrics(
    val minCardW: Float,
    val maxCardW: Float,
    /** 拆成两行时的牌宽封顶（0.17.0 新增，单行时仍用 maxCardW） */
    val twoRowMaxCardW: Float,
    val gap: Float,
    val maxGap: Float,
    val fanOverlap: Float,
)

data class TableMetrics(
    val bucket: TableBucket,
    val landscape: Boolean,
    val compactLandscape: Boolean,
    val largePortrait: Boolean,
    val hPad: Float,
    val bottomPad: Float,
    /** 竖屏：记牌条是否作为独立带放在顶栏与牌桌之间（不再浮在牌桌上与对家头像相撞） */
    val counterBand: Boolean,
    val counterBandHeight: Float,
    val counterTwoRows: Boolean,
    val counterCompact: Boolean,
    val counterInsideTable: Boolean,
    /** RoundPlaque 在牌桌内的顶部偏移（竖屏 8dp：记牌条已移出牌桌） */
    val roundPlaqueTop: Float,
    val roundPlaqueWidth: Float,
    val roundPlaqueCompact: Boolean,
    val trickW: Float,
    val seatAvatar: Float,
    val oppSeatTop: Float,
    val sideSeatPad: Float,
    val sideSeatOffsetY: Float,
    val selfSeatPad: Float,
    val oppPlayTop: Float,
    val sidePlayInset: Float,
    val sidePlayOffsetY: Float,
    /** 自己出牌区距牌桌底部的距离：竖屏抬到「自己铭牌」上方，避免两者相撞 */
    val selfPlayLift: Float,
    val logToastBottom: Float,
    /** 操作区固定总高；竖屏始终两行（状态行 + 按钮行），不随回合上下跳 */
    val actionFixedHeight: Float,
    val actionPortraitTwoRow: Boolean,
    val actionBtnH: Float,
    val actionSmallH: Float,
    val actionPrimaryMinW: Float,
    val actionHintMinW: Float,
    val actionClearMinW: Float,
    val hand: HandMetrics,
    /** 结算面板最大内容宽度 */
    val settlementMaxW: Float,
)

fun tableBucketOf(widthDp: Float, heightDp: Float): TableBucket {
    val landscape = widthDp > heightDp * 1.12f
    return when {
        landscape && heightDp < 500f -> TableBucket.HC
        landscape && widthDp >= 1000f && heightDp >= 600f -> TableBucket.HL
        landscape -> TableBucket.H
        widthDp < 380f || heightDp < 720f -> TableBucket.VS
        else -> TableBucket.V
    }
}

fun tableMetrics(bucket: TableBucket): TableMetrics = when (bucket) {
    TableBucket.V -> TableMetrics(
        bucket = TableBucket.V,
        landscape = false,
        compactLandscape = false,
        largePortrait = true,
        hPad = 8f,
        bottomPad = 4f,
        counterBand = true,
        counterBandHeight = 30f,
        counterTwoRows = true,
        counterCompact = false,
        counterInsideTable = false,
        roundPlaqueTop = 8f,
        roundPlaqueWidth = 128f,
        roundPlaqueCompact = false,
        trickW = 44f,
        seatAvatar = 44f,
        oppSeatTop = 6f,
        sideSeatPad = 8f,
        sideSeatOffsetY = -26f,
        selfSeatPad = 8f,
        oppPlayTop = 118f,
        sidePlayInset = 76f,
        sidePlayOffsetY = 64f,
        selfPlayLift = 84f,
        logToastBottom = 150f,
        actionFixedHeight = 84f,
        actionPortraitTwoRow = true,
        actionBtnH = 40f,
        actionSmallH = 36f,
        actionPrimaryMinW = 104f,
        actionHintMinW = 76f,
        actionClearMinW = 62f,
        hand = HandMetrics(minCardW = 46f, maxCardW = 60f, twoRowMaxCardW = 56f, gap = 3f, maxGap = 8f, fanOverlap = 0.12f),
        settlementMaxW = 520f,
    )

    TableBucket.VS -> TableMetrics(
        bucket = TableBucket.VS,
        landscape = false,
        compactLandscape = false,
        largePortrait = true,
        hPad = 6f,
        bottomPad = 4f,
        counterBand = true,
        counterBandHeight = 28f,
        counterTwoRows = true,
        counterCompact = false,
        counterInsideTable = false,
        roundPlaqueTop = 8f,
        roundPlaqueWidth = 116f,
        roundPlaqueCompact = false,
        trickW = 36f,
        seatAvatar = 40f,
        oppSeatTop = 6f,
        sideSeatPad = 6f,
        sideSeatOffsetY = -20f,
        selfSeatPad = 6f,
        oppPlayTop = 94f,
        sidePlayInset = 64f,
        sidePlayOffsetY = 54f,
        selfPlayLift = 78f,
        logToastBottom = 136f,
        actionFixedHeight = 84f,
        actionPortraitTwoRow = true,
        actionBtnH = 38f,
        actionSmallH = 34f,
        actionPrimaryMinW = 100f,
        actionHintMinW = 72f,
        actionClearMinW = 58f,
        hand = HandMetrics(minCardW = 42f, maxCardW = 54f, twoRowMaxCardW = 52f, gap = 3f, maxGap = 8f, fanOverlap = 0.12f),
        settlementMaxW = 520f,
    )

    TableBucket.H, TableBucket.HL -> TableMetrics(
        bucket = bucket,
        landscape = true,
        compactLandscape = false,
        largePortrait = false,
        hPad = 8f,
        bottomPad = 4f,
        counterBand = false,
        counterBandHeight = 0f,
        counterTwoRows = false,
        counterCompact = false,
        counterInsideTable = true,
        // 0.20.2：横屏「第 N 轮」与记牌条改为同一个左上 Column 顺序排（间距 5dp）；此值仅作近似布局校验
        roundPlaqueTop = 38f,
        roundPlaqueWidth = 136f,
        roundPlaqueCompact = false,
        trickW = 44f,
        seatAvatar = 40f,
        oppSeatTop = 5f,
        sideSeatPad = 6f,
        sideSeatOffsetY = -10f,
        selfSeatPad = 5f,
        oppPlayTop = 104f,
        sidePlayInset = 86f,
        sidePlayOffsetY = 56f,
        selfPlayLift = 8f,
        logToastBottom = 80f,
        actionFixedHeight = 38f,
        actionPortraitTwoRow = false,
        actionBtnH = 38f,
        actionSmallH = 34f,
        actionPrimaryMinW = 76f,
        actionHintMinW = 58f,
        actionClearMinW = 50f,
        hand = HandMetrics(minCardW = 50f, maxCardW = 66f, twoRowMaxCardW = 62f, gap = 3f, maxGap = 8f, fanOverlap = 0.07f),
        settlementMaxW = 920f,
    )

    TableBucket.HC -> TableMetrics(
        bucket = TableBucket.HC,
        landscape = true,
        compactLandscape = true,
        largePortrait = false,
        hPad = 4f,
        bottomPad = 2f,
        counterBand = false,
        counterBandHeight = 0f,
        counterTwoRows = false,
        counterCompact = true,
        counterInsideTable = true,
        // 0.20.2：紧凑横屏记牌条与轮次牌同列竖排（间距 3dp），避免矮屏文字放大时重叠
        roundPlaqueTop = 27f,
        roundPlaqueWidth = 140f,
        roundPlaqueCompact = true,
        trickW = 30f,
        seatAvatar = 32f,
        oppSeatTop = 3f,
        sideSeatPad = 4f,
        sideSeatOffsetY = -2f,
        selfSeatPad = 4f,
        oppPlayTop = 42f,
        // 紧凑横屏左右座位竖牌宽 58dp + 边距 4dp，出牌区缩进 72dp 留出 10dp 间隙（实机 727×409dp 验证后从 62 上调）
        sidePlayInset = 72f,
        sidePlayOffsetY = 2f,
        selfPlayLift = 4f,
        logToastBottom = 48f,
        actionFixedHeight = 30f,
        actionPortraitTwoRow = false,
        actionBtnH = 30f,
        actionSmallH = 28f,
        actionPrimaryMinW = 56f,
        actionHintMinW = 46f,
        actionClearMinW = 38f,
        hand = HandMetrics(minCardW = 34f, maxCardW = 42f, twoRowMaxCardW = 38f, gap = 2f, maxGap = 6f, fanOverlap = 0.08f),
        settlementMaxW = 920f,
    )
}

/** 横屏牌桌内记牌条距牌桌顶部的 padding */
fun counterStripTopDp(bucket: TableBucket): Float =
    if (tableMetrics(bucket).compactLandscape) 2f else 6f

/** 横屏记牌条自然高度（两行小字 + 上下 padding；0.20.2 起用于校验与轮次牌的顺序间距） */
fun counterStripHeightDp(bucket: TableBucket): Float =
    if (tableMetrics(bucket).compactLandscape) 21f else 26f

/** CounterStrip 近似宽度（含内边距、间距与「级X」加宽），用于布局不重叠断言 */
fun counterStripWidthDp(bucket: TableBucket): Float {
    val m = tableMetrics(bucket)
    val cols = if (m.counterTwoRows) 8 else 16
    val levelExtra = if (m.counterCompact) 8f else 10f
    return if (m.counterCompact) cols * 12.5f - 1.5f + 8f + levelExtra else cols * 18.5f - 3.5f + 12f + levelExtra
}

// ------------------------------------------------------------------ 布局区域与不重叠断言（JVM 单测用）

data class LayoutRect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    fun overlaps(other: LayoutRect): Boolean =
        left < other.right - 0.01f && other.left < right - 0.01f && top < other.bottom - 0.01f && other.top < bottom - 0.01f

    companion object {
        fun of(left: Float, top: Float, width: Float, height: Float) = LayoutRect(left, top, left + width, top + height)
    }
}

data class TableZones(
    val bucket: TableBucket,
    val screenW: Float,
    val screenH: Float,
    val topHudBottom: Float,
    val counter: LayoutRect,
    val tableTop: Float,
    val tableBottom: Float,
    val oppSeat: LayoutRect,
    val roundPlaque: LayoutRect,
    val oppPlay: LayoutRect,
    val selfSeat: LayoutRect,
    val selfPlay: LayoutRect,
    val actionBar: LayoutRect,
    val hand: LayoutRect,
)

/**
 * 近似复算各区域矩形（与实际 Compose 使用同一份 TableMetrics 的尺寸）：
 * 用于断言四个硬约束：
 * 1) 记牌条不与对家座位重叠（横屏）/ 记牌条独立带在牌桌之上（竖屏）；
 * 2) 轮次牌不与对家座位重叠；
 * 3) 自己出牌区不与自己座位铭牌重叠；
 * 4) 操作区不压手牌、手牌不越出屏幕底部安全留白。
 */
fun tableZones(screenW: Float, screenH: Float, bucket: TableBucket = tableBucketOf(screenW, screenH)): TableZones {
    val m = tableMetrics(bucket)
    val handH = 2f * (m.hand.twoRowMaxCardW * HAND_CARD_ASPECT + 5f)
    val handTop = screenH - m.bottomPad - handH
    val actionBottom = handTop - 2f
    val actionTop = actionBottom - m.actionFixedHeight
    val actionBar = LayoutRect(m.hPad, actionTop, screenW - m.hPad, actionBottom)
    val hand = LayoutRect(m.hPad, handTop, screenW - m.hPad, screenH - m.bottomPad)

    if (!m.landscape) {
        val topHudBottom = 65f
        val counterW = counterStripWidthDp(bucket)
        val counter = LayoutRect.of(m.hPad, topHudBottom + 2f, counterW, m.counterBandHeight)
        val tableTop = counter.bottom + 2f
        val infoH = 18f
        val tableBottom = actionTop - 2f - infoH
        val seatH = if (bucket == TableBucket.V) 100f else 84f
        val selfSeatH = if (bucket == TableBucket.V) 58f else 52f
        val seatW = if (bucket == TableBucket.V) 86f else 82f
        val oppSeat = LayoutRect.of(screenW / 2f - seatW / 2f, tableTop + m.oppSeatTop, seatW, seatH)
        val roundW = m.roundPlaqueWidth
        val roundH = if (bucket == TableBucket.V) 48f else 44f
        val roundPlaque = LayoutRect.of(m.hPad, tableTop + m.roundPlaqueTop, roundW, roundH)
        val oppPlayW = 4f * m.trickW * 0.80f
        val oppPlayH = m.trickW * HAND_CARD_ASPECT
        val oppPlay = LayoutRect.of(screenW / 2f - oppPlayW / 2f, tableTop + m.oppPlayTop, oppPlayW, oppPlayH)
        val selfSeatW = if (bucket == TableBucket.V) 130f else 110f
        val selfSeat = LayoutRect(
            m.hPad,
            tableBottom - m.selfSeatPad - selfSeatH,
            m.hPad + selfSeatW,
            tableBottom - m.selfSeatPad,
        )
        val selfPlayW = 4f * m.trickW * 0.805f
        val selfPlayH = m.trickW * HAND_CARD_ASPECT
        val selfPlayBottom = tableBottom - m.selfPlayLift
        val selfPlay = LayoutRect(
            screenW / 2f - selfPlayW / 2f,
            selfPlayBottom - selfPlayH,
            screenW / 2f + selfPlayW / 2f,
            selfPlayBottom,
        )
        return TableZones(bucket, screenW, screenH, topHudBottom, counter, tableTop, tableBottom, oppSeat, roundPlaque, oppPlay, selfSeat, selfPlay, actionBar, hand)
    }

    val topBarH = if (m.compactLandscape) 30f else 36f
    val tableTop = topBarH + 2f
    val tableBottom = actionTop - 2f
    val seatW = if (m.compactLandscape) 132f else 86f
    val seatH = if (m.compactLandscape) 36f else 80f
    val oppSeat = LayoutRect.of(screenW / 2f - seatW / 2f, tableTop + m.oppSeatTop, seatW, seatH)
    val counterW = counterStripWidthDp(bucket)
    val counterH = counterStripHeightDp(bucket)
    val counterPadTop = counterStripTopDp(bucket)
    val counter = LayoutRect.of(m.hPad, tableTop + counterPadTop, counterW, counterH)
    val roundH = if (m.compactLandscape) 22f else 48f
    val roundPlaque = LayoutRect.of(m.hPad, tableTop + m.roundPlaqueTop, m.roundPlaqueWidth, roundH)
    val oppPlayW = 4f * m.trickW * 0.80f
    val oppPlayH = m.trickW * HAND_CARD_ASPECT
    val oppPlay = LayoutRect.of(screenW / 2f - oppPlayW / 2f, tableTop + m.oppPlayTop, oppPlayW, oppPlayH)
    val selfSeatW = if (m.compactLandscape) 110f else 128f
    val selfSeatH = if (m.compactLandscape) 38f else 50f
    val selfSeat = LayoutRect(
        m.hPad,
        tableBottom - m.selfSeatPad - selfSeatH,
        m.hPad + selfSeatW,
        tableBottom - m.selfSeatPad,
    )
    val selfPlayW = 4f * m.trickW * 0.805f
    val selfPlayH = m.trickW * HAND_CARD_ASPECT
    val selfPlayBottom = tableBottom - m.selfPlayLift
    val selfPlay = LayoutRect(
        screenW / 2f - selfPlayW / 2f,
        selfPlayBottom - selfPlayH,
        screenW / 2f + selfPlayW / 2f,
        selfPlayBottom,
    )
    return TableZones(bucket, screenW, screenH, tableTop, counter, tableTop, tableBottom, oppSeat, roundPlaque, oppPlay, selfSeat, selfPlay, actionBar, hand)
}