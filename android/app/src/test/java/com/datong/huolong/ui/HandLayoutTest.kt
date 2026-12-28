package com.datong.huolong.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 0.11.0 手牌自适应布局（牌宽/行列/均布/叠压）单测 */
class HandLayoutTest {

    private val eps = 0.05f

    private fun assertNear(expected: Float, actual: Float, msg: String = "") {
        assertEquals(msg, expected, actual, eps)
    }

    @Test
    fun emptyHand_hasNoRows() {
        val l = handLayout(availWidth = 690f, count = 0, minCardW = 46f, maxCardW = 60f, gap = 6f)
        assertEquals(0, l.rows)
        assertEquals(0, l.perRow)
        assertNear(0f, l.rowWidth)
        assertFalse(l.dense)
    }

    @Test
    fun singleCard_usesMaxWidth() {
        val l = handLayout(availWidth = 690f, count = 1, minCardW = 46f, maxCardW = 60f, gap = 6f, maxGap = 12f)
        assertEquals(1, l.rows)
        assertEquals(1, l.perRow)
        assertNear(60f, l.cardW)
        assertNear(60f, l.rowWidth)
        assertFalse(l.dense)
    }

    @Test
    fun landscapeTwentyCards_singleRowFillsWidth() {
        // 横屏 1280dp 屏可用约 1250dp：20 张单行，牌宽被放大到上限 56dp 并把余量摊到行距（≤14dp）
        val l = handLayout(availWidth = 1250f, count = 20, minCardW = 46f, maxCardW = 56f, gap = 6f, maxGap = 14f)
        assertEquals(1, l.rows)
        assertEquals(20, l.perRow)
        assertNear(56f, l.cardW)
        assertNear(1250f, l.rowWidth, msg = "单行应铺满整行")
        assertFalse(l.dense)
        assertTrue(l.step > l.cardW)
    }

    @Test
    fun portraitNineCards_growToMaxAndSpread() {
        // 竖屏 9 张：牌宽从原来固定 44dp 放大到上限 60dp，行距从 6dp 放宽但不超过 12dp，整行居中占 85% 以上
        val l = handLayout(availWidth = 690f, count = 9, minCardW = 46f, maxCardW = 60f, gap = 6f, maxGap = 12f)
        assertEquals(1, l.rows)
        assertEquals(9, l.perRow)
        assertNear(60f, l.cardW)
        assertNear(72f, l.step)
        assertNear(636f, l.rowWidth)
        assertTrue("rowWidth=${l.rowWidth}", l.rowWidth / 690f > 0.85f)
        assertFalse(l.dense)
    }

    @Test
    fun portraitTwentySevenCards_twoRowsNoOverlap() {
        // 竖屏 27 张超过单行容量（13 张），拆两行各 14 张：保持最小牌宽 46dp、行内均匀铺满
        val l = handLayout(availWidth = 690f, count = 27, minCardW = 46f, maxCardW = 60f, gap = 6f, maxGap = 12f)
        assertEquals(2, l.rows)
        assertEquals(14, l.perRow)
        assertNear(46f, l.cardW)
        assertNear((690f - 46f) / 13f, l.step)
        assertNear(690f, l.rowWidth)
        assertFalse("46dp 牌宽配 49.5dp 步进不应算叠压", l.dense)
    }

    @Test
    fun landscapeTwentyFiveCards_twoRowsCappedAndSpread() {
        // 横屏 25 张：单行放不下（上限 24），拆两行各 13 张；牌宽封顶 56dp，行距最多放到 maxGap=14dp
        val l = handLayout(availWidth = 1250f, count = 25, minCardW = 46f, maxCardW = 56f, gap = 6f, maxGap = 14f)
        assertEquals(2, l.rows)
        assertEquals(13, l.perRow)
        assertNear(56f, l.cardW)
        assertNear(70f, l.step)
        assertNear(896f, l.rowWidth)
        assertFalse(l.dense)
    }

    @Test
    fun portraitThirtyTwoCards_overlapOnly3dp_keepsFullFace() {
        // 竖屏 32 张：两行各 16 张，46dp 牌宽按 42.9dp 步进只压 3dp，中央大花色完整可见 → 不切紧凑牌面
        val l = handLayout(availWidth = 690f, count = 32, minCardW = 46f, maxCardW = 60f, gap = 6f, maxGap = 12f)
        assertEquals(2, l.rows)
        assertEquals(16, l.perRow)
        assertNear(46f, l.cardW)
        assertNear((690f - 46f) / 15f, l.step)
        assertTrue(l.step < l.cardW)
        assertFalse(l.dense)
    }

    @Test
    fun thirtySevenCards_portraitOverlapsButKeepsFullFace() {
        // 0.14.0 竖屏 37 张（可用 716dp）：两行各 19 张，46dp 牌宽按 37.2dp 步进压 19.1%（<20%）→ 保留完整地标牌面
        val l = handLayout(availWidth = 716f, count = 37, minCardW = 46f, maxCardW = 64f, gap = 3f, maxGap = 8f, fanOverlap = 0.10f)
        assertEquals(2, l.rows)
        assertEquals(19, l.perRow)
        assertNear((716f - 46f) / 18f, l.step)
        assertFalse(l.dense)
    }

    @Test
    fun veryManyCards_portraitMarksDense() {
        // 0.14.0 竖屏 39 张（可用 716dp）：两行各 20 张，步进 35.3dp 只露出 76.6%（<80%）→ 切紧凑角标牌面
        val l = handLayout(availWidth = 716f, count = 39, minCardW = 46f, maxCardW = 64f, gap = 3f, maxGap = 8f, fanOverlap = 0.10f)
        assertEquals(2, l.rows)
        assertEquals(20, l.perRow)
        assertTrue(l.step < l.cardW * 0.80f)
        assertTrue(l.dense)
    }

    @Test
    fun fortyCards_portraitOverlapsAndMarksDense() {
        // 竖屏 39 张（可用 690dp）：两行各 20 张，最小牌宽 46dp 都放不下 → 保持 46dp、行内叠压并标记 dense
        val l = handLayout(availWidth = 690f, count = 39, minCardW = 46f, maxCardW = 60f, gap = 6f, maxGap = 12f)
        assertEquals(2, l.rows)
        assertEquals(20, l.perRow)
        assertNear(46f, l.cardW)
        assertNear((690f - 46f) / 19f, l.step)
        assertTrue(l.step < l.cardW)
        assertTrue(l.dense)
        assertNear(690f, l.rowWidth)
    }

    @Test
    fun compactLandscape_twentyCardsSingleRowFits() {
        // 手机横屏紧凑托盘（823dp 宽，可用约 800dp）：20 张单行 37dp 宽、不叠压
        val l = handLayout(availWidth = 800f, count = 20, minCardW = 34f, maxCardW = 38f, gap = 3f, maxGap = 10f)
        assertEquals(1, l.rows)
        assertEquals(20, l.perRow)
        assertTrue(l.cardW in 34f..38f)
        assertNear(800f, l.rowWidth)
        assertFalse(l.dense)
    }

    @Test
    fun aspectRatio_isPokerStandard() {
        val l = handLayout(availWidth = 690f, count = 9, minCardW = 46f, maxCardW = 60f, gap = 6f)
        assertNear(1.42f, HAND_CARD_ASPECT)
        assertNear(l.cardW * 1.42f, l.cardH)
    }

    @Test
    fun landscapeThirtyNineCards_fanOverlap_biggerAndCompact() {
        // 0.14.0 横屏 39 张（可用 1276dp）：允许 7% 扇形微叠压 → 牌宽放大到 66dp，整行铺满且只压 2~3dp
        val l = handLayout(
            availWidth = 1276f, count = 39, minCardW = 50f, maxCardW = 66f, gap = 3f, maxGap = 8f, fanOverlap = 0.07f,
        )
        assertEquals(2, l.rows)
        assertEquals(20, l.perRow)
        assertNear(66f, l.cardW)
        assertNear((1276f - 66f) / 19f, l.step)
        assertTrue(l.step < l.cardW)
        assertTrue("微叠压不超过 8%", l.step >= l.cardW * 0.92f)
        assertFalse(l.dense)
        assertNear(1276f, l.rowWidth)
    }

    @Test
    fun landscapeTwentyOneCards_fanOverlap_singleRowBigger() {
        // 0.14.0 横屏 21 张：单行居中，允许微叠压后牌宽从 57.9dp 放大到约 64.4dp
        val l = handLayout(
            availWidth = 1276f, count = 21, minCardW = 50f, maxCardW = 66f, gap = 3f, maxGap = 8f, fanOverlap = 0.07f,
        )
        assertEquals(1, l.rows)
        assertEquals(21, l.perRow)
        assertNear(1276f / (1f + 20f * 0.93f), l.cardW)
        assertTrue(l.cardW > 63f)
        assertEquals(l.cardW * 1.42f, l.cardH, eps)
        assertFalse(l.dense)
    }

    @Test
    fun portraitThirtyOneCards_fanOverlap_biggerThanMinNoDense() {
        // 0.14.0 竖屏 31 张（可用 716dp）：两行各 16 张，允许 10% 微叠压 → 牌宽 49.4dp（原 46dp 死宽），保持完整牌面
        val l = handLayout(
            availWidth = 716f, count = 31, minCardW = 46f, maxCardW = 64f, gap = 3f, maxGap = 8f, fanOverlap = 0.10f,
        )
        assertEquals(2, l.rows)
        assertEquals(16, l.perRow)
        assertNear(716f / (1f + 15f * 0.90f), l.cardW)
        assertTrue(l.cardW > 49f)
        assertFalse(l.dense)
    }

    @Test
    fun veryManyCardsOnNarrowScreen_staysPositiveAndFillsWidth() {
        val l = handLayout(availWidth = 300f, count = 39, minCardW = 46f, maxCardW = 60f, gap = 6f, maxGap = 12f)
        assertEquals(2, l.rows)
        assertEquals(20, l.perRow)
        assertNear(46f, l.cardW)
        assertTrue(l.step > 0f)
        assertTrue(l.dense)
        assertNear(300f, l.rowWidth)
    }

    // ---------------------------------------------------------------- 0.17.0 分档手牌尺寸

    @Test
    fun twoRowMaxCardW_capsLandscapeTwoRowWidth() {
        // 横屏 39 张（1276dp 可用）：旧版两行牌宽放大到 66dp；0.17.0 两行封顶 62dp，给牌桌/操作区留高度
        val hm = tableMetrics(TableBucket.H).hand
        val l = handLayout(
            availWidth = 1276f, count = 39,
            minCardW = hm.minCardW, maxCardW = hm.maxCardW, gap = hm.gap, maxGap = hm.maxGap,
            fanOverlap = hm.fanOverlap, twoRowMaxCardW = hm.twoRowMaxCardW,
        )
        assertEquals(2, l.rows)
        assertEquals(20, l.perRow)
        assertTrue("two-row width ${l.cardW} should be capped at ${hm.twoRowMaxCardW}", l.cardW <= hm.twoRowMaxCardW + eps)
        assertTrue("two-row width ${l.cardW} still near cap", l.cardW >= hm.twoRowMaxCardW - 1.5f)
        assertNear(1276f, l.rowWidth)
        assertFalse(l.dense)
    }

    @Test
    fun twoRowMaxCardW_singleRowStillUsesMaxCardW() {
        // 单行不受 twoRowMaxCardW 影响：横屏 20 张仍可用到 maxCardW 66dp
        val hm = tableMetrics(TableBucket.H).hand
        val l = handLayout(
            availWidth = 1276f, count = 20,
            minCardW = hm.minCardW, maxCardW = hm.maxCardW, gap = hm.gap, maxGap = hm.maxGap,
            fanOverlap = hm.fanOverlap, twoRowMaxCardW = hm.twoRowMaxCardW,
        )
        assertEquals(1, l.rows)
        assertNear(hm.maxCardW, l.cardW)
    }

    @Test
    fun allBuckets_commonHandCounts_neverOverflowOrExceedTwoRows() {
        val cases = listOf(
            TableBucket.V to 368f,
            TableBucket.VS to 336f,
            TableBucket.H to 900f,
            TableBucket.HL to 1240f,
            TableBucket.HC to 700f,
        )
        val counts = listOf(6, 21, 27, 33, 37, 39, 45)
        for ((bucket, avail) in cases) {
            val hm = tableMetrics(bucket).hand
            for (count in counts) {
                val l = handLayout(
                    availWidth = avail, count = count,
                    minCardW = hm.minCardW, maxCardW = hm.maxCardW, gap = hm.gap, maxGap = hm.maxGap,
                    fanOverlap = hm.fanOverlap, twoRowMaxCardW = hm.twoRowMaxCardW,
                )
                assertEquals("$bucket $count rows", true, l.rows in 1..2)
                assertTrue("$bucket $count cardW=${l.cardW} < min", l.cardW >= hm.minCardW - eps)
                assertTrue("$bucket $count cardW=${l.cardW} > max", l.cardW <= hm.maxCardW + eps)
                if (l.rows == 2) {
                    assertTrue("$bucket $count two-row cardW=${l.cardW} > cap", l.cardW <= hm.twoRowMaxCardW + eps)
                }
                assertTrue("$bucket $count rowWidth=${l.rowWidth} > avail=$avail", l.rowWidth <= avail + 0.5f)
                assertEquals("$bucket $count step=${l.step} <= 0", true, l.step > 0f)
                assertTrue("$bucket $count 排不下", count <= l.perRow * l.rows)
                if (l.rows == 1) assertEquals("$bucket $count 单行应全排", count, l.perRow)
            }
        }
    }
}