package com.datong.huolong.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 0.17.0 横竖屏统一分档与布局硬约束单测：
 * 1) 档位划分（V/VS/H/HC/HL）；
 * 2) 各档尺寸合法性（手牌上下限、两行封顶、操作条高度）；
 * 3) 四个代表性分辨率下四家座位/出牌区/轮次牌/记牌条/操作区/手牌互不重叠且不越界。
 */
class TableLayoutSpecTest {

    @Test
    fun bucketClassification_matchesBreakpoints() {
        assertEquals(TableBucket.V, tableBucketOf(390f, 844f))
        assertEquals(TableBucket.V, tableBucketOf(384f, 854f))
        assertEquals(TableBucket.V, tableBucketOf(412f, 915f))
        assertEquals(TableBucket.VS, tableBucketOf(360f, 640f))
        assertEquals(TableBucket.VS, tableBucketOf(375f, 700f)) // 高 < 720 归小屏
        assertEquals(TableBucket.HC, tableBucketOf(640f, 360f))
        assertEquals(TableBucket.HC, tableBucketOf(727f, 409f))
        assertEquals(TableBucket.HC, tableBucketOf(823f, 411f))
        assertEquals(TableBucket.H, tableBucketOf(960f, 540f))
        assertEquals(TableBucket.HL, tableBucketOf(1280f, 720f))
        assertEquals(TableBucket.HL, tableBucketOf(1024f, 600f))
    }

    @Test
    fun metrics_handRangesAndTwoRowCapAreValid() {
        for (bucket in TableBucket.entries) {
            val m = tableMetrics(bucket)
            assertEquals(bucket, m.bucket)
            val h = m.hand
            assertTrue("$bucket min>0", h.minCardW > 0f)
            assertTrue("$bucket max>=min", h.maxCardW >= h.minCardW)
            assertTrue("$bucket twoRow in [min,max]", h.twoRowMaxCardW in h.minCardW..h.maxCardW)
            assertTrue("$bucket gap<=maxGap", h.gap <= h.maxGap)
            assertTrue("$bucket fan 0..0.12", h.fanOverlap in 0f..0.12f)
            assertTrue("$bucket trickW>0", m.trickW > 0f)
            assertTrue("$bucket settlementMaxW>=320", m.settlementMaxW >= 320f)
            if (m.landscape) {
                assertTrue("$bucket 横屏记牌条在牌桌内", m.counterInsideTable)
                assertFalse("$bucket 横屏记牌条单行", m.counterTwoRows)
                assertEquals("$bucket landscape", m.landscape, !m.actionPortraitTwoRow)
            } else {
                assertTrue("$bucket 竖屏记牌条独立带", m.counterBand)
                assertTrue("$bucket 竖屏记牌条在牌桌外", m.counterBandHeight > 0f && !m.counterInsideTable)
                assertTrue("$bucket 竖屏操作区两行", m.actionPortraitTwoRow)
                assertEquals(84f, m.actionFixedHeight, 0.01f)
            }
        }
        // 竖屏自己出牌区抬高到铭牌上方（自出牌底距 > 铭牌高度量级）
        assertTrue(tableMetrics(TableBucket.V).selfPlayLift > 70f)
        assertTrue(tableMetrics(TableBucket.VS).selfPlayLift > 70f)
        // 横屏自己出牌区贴近桌底
        assertTrue(tableMetrics(TableBucket.H).selfPlayLift <= 12f)
        assertTrue(tableMetrics(TableBucket.HC).selfPlayLift <= 8f)
    }

    private fun assertNoOverlap(a: LayoutRect, b: LayoutRect, msg: String) {
        assertFalse("$msg: $a overlaps $b", a.overlaps(b))
    }

    private fun assertZones(screenW: Float, screenH: Float) {
        val bucket = tableBucketOf(screenW, screenH)
        val z = tableZones(screenW, screenH, bucket)
        val tag = "$bucket ${screenW.toInt()}x${screenH.toInt()}"
        // 1) 记牌条不与对家座位重叠；竖屏记牌条独立带在牌桌上方
        assertNoOverlap(z.counter, z.oppSeat, "$tag 记牌条/对家")
        if (!tableMetrics(bucket).landscape) {
            assertTrue("$tag 记牌条独立带位置", z.counter.bottom <= z.tableTop + 0.01f)
            assertTrue("$tag 记牌条在顶栏下方", z.counter.top >= z.topHudBottom)
        }
        // 2) 轮次牌不压对家座位，也不压记牌条
        assertNoOverlap(z.roundPlaque, z.oppSeat, "$tag 轮次牌/对家")
        assertNoOverlap(z.roundPlaque, z.counter, "$tag 轮次牌/记牌条")
        // 3) 自己出牌区不压自己铭牌
        assertNoOverlap(z.selfPlay, z.selfSeat, "$tag 自己出牌/自己铭牌")
        // 4) 操作区不压手牌；手牌不越出底部安全留白
        assertNoOverlap(z.actionBar, z.hand, "$tag 操作区/手牌")
        assertTrue("$tag 手牌越出底部：${z.hand.bottom} > $screenH", z.hand.bottom <= screenH + 0.01f)
        assertTrue("$tag 手牌底部应有留白", z.hand.bottom <= screenH - tableMetrics(bucket).bottomPad + 0.01f)
        // 额外：对家出牌不压对家座位；自己出牌不压操作区；横向不越界
        assertNoOverlap(z.oppPlay, z.oppSeat, "$tag 对家出牌/对家座位")
        assertNoOverlap(z.oppPlay, z.roundPlaque, "$tag 对家出牌/轮次牌")
        assertNoOverlap(z.selfPlay, z.actionBar, "$tag 自己出牌/操作区")
        for ((name, r) in listOf(
            "counter" to z.counter, "roundPlaque" to z.roundPlaque, "oppSeat" to z.oppSeat,
            "oppPlay" to z.oppPlay, "selfSeat" to z.selfSeat, "selfPlay" to z.selfPlay,
            "actionBar" to z.actionBar, "hand" to z.hand,
        )) {
            assertTrue("$tag $name 左越界 ${r.left}", r.left >= -0.01f)
            assertTrue("$tag $name 右越界 ${r.right} > $screenW", r.right <= screenW + 0.01f)
        }
        // 牌桌区上下顺序合理
        assertTrue("$tag tableTop < tableBottom", z.tableTop < z.tableBottom)
        assertTrue("$tag selfPlay 在牌桌内", z.selfPlay.bottom <= z.tableBottom + 0.01f && z.selfPlay.top >= z.tableTop)
    }

    @Test
    fun zones_verticalStandard_390x844_noOverlap() {
        assertZones(390f, 844f)
    }

    @Test
    fun zones_verticalSmall_360x640_noOverlap() {
        assertZones(360f, 640f)
    }

    @Test
    fun zones_horizontalStandard_960x540_noOverlap() {
        assertZones(960f, 540f)
    }

    @Test
    fun zones_horizontalLarge_1280x720_noOverlap() {
        assertZones(1280f, 720f)
    }

    @Test
    fun zones_compactLandscape_727x409_noOverlap() {
        assertZones(727f, 409f)
    }

    @Test
    fun counterStripWidth_landscapeDodgesCenterSeat() {
        // 横屏记牌条靠左，对家胶囊居中：在 727dp（紧凑）与 960dp（标准）上水平方向必须留出间隙
        for ((w, h) in listOf(727f to 409f, 823f to 411f, 960f to 540f, 1280f to 720f)) {
            val bucket = tableBucketOf(w, h)
            val z = tableZones(w, h, bucket)
            val gap = z.oppSeat.left - z.counter.right
            assertTrue("${w.toInt()}x${h.toInt()} 记牌条与对家间距=$gap", gap > 4f)
        }
    }

    @Test
    fun landscapeRoundPlaque_sitsBelowCounterStripWithPositiveGap() {
        // 0.20.2：横屏轮次牌与记牌条在同一个左上 Column 顺序排列，轮的 top 必须大于记牌条底部，至少留 3dp 间距
        for (bucket in listOf(TableBucket.H, TableBucket.HL, TableBucket.HC)) {
            val m = tableMetrics(bucket)
            val counterBottom = counterStripTopDp(bucket) + counterStripHeightDp(bucket)
            val gap = m.roundPlaqueTop - counterBottom
            assertTrue("$bucket 轮次牌在记牌条下方需留间距，gap=$gap", gap >= 3f)
        }
        // H: 6+26=32，轮次牌 top 38，留 6dp；HC: 2+21=23，轮次牌 top 27，留 4dp
        assertEquals(6f, tableMetrics(TableBucket.H).roundPlaqueTop - (counterStripTopDp(TableBucket.H) + counterStripHeightDp(TableBucket.H)), 0.01f)
        assertEquals(4f, tableMetrics(TableBucket.HC).roundPlaqueTop - (counterStripTopDp(TableBucket.HC) + counterStripHeightDp(TableBucket.HC)), 0.01f)
    }

    @Test
    fun compactLandscape_sidePlayClearsSideSeatColumn() {
        // 实机 727×409dp 回归：紧凑横屏左右座位竖牌宽 58dp + 边距 4dp，侧边出牌区必须缩进 ≥ 66dp，否则牌面会被座位胶囊压住
        val w = 727f
        val m = tableMetrics(TableBucket.HC)
        val seatLeft = w - m.hPad - m.sideSeatPad - 58f
        val playRight = w - m.hPad - m.sidePlayInset
        val gap = seatLeft - playRight
        assertTrue("紧凑横屏侧边出牌与座位间距=$gap dp 太小", gap >= 6f)
        // 标准横屏同样要留出间隙（座位约 64dp 宽）
        val mh = tableMetrics(TableBucket.H)
        val gapH = (w + 200f - mh.hPad - mh.sideSeatPad - 64f) - (w + 200f - mh.hPad - mh.sidePlayInset)
        assertTrue("标准横屏侧边出牌与座位间距=$gapH dp 太小", gapH >= 6f)
    }
}