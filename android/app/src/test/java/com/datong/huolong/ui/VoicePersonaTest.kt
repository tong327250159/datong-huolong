package com.datong.huolong.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 0.18.0 语音真人感：同桌四个座位使用四套不同声线；自己始终用设置里选的音色包 */
class VoicePersonaTest {

    @Test
    fun mySeatAlwaysUsesSelectedVariant() {
        for (own in VoiceKeys.VARIANTS) {
            for (mySeat in 0..3) {
                assertEquals(own, VoiceKeys.seatVariant(own, mySeat, mySeat))
            }
        }
    }

    @Test
    fun otherSeatsUseThreeDistinctVoicesNoneEqualToMine() {
        for (own in VoiceKeys.VARIANTS) {
            for (mySeat in 0..3) {
                val others = (0..3).filter { it != mySeat }.map { VoiceKeys.seatVariant(own, mySeat, it) }
                assertEquals("另外三席应各用一种音色", 3, others.toSet().size)
                assertTrue("另外三席不应再用自己的音色", others.none { it == own })
                assertEquals("四席合计应覆盖四套音色", 4, (others + own).toSet().size)
                assertTrue("音色包必须是内置四套之一", others.all { it in VoiceKeys.VARIANTS })
            }
        }
    }

    @Test
    fun seatVoiceIsStableWithinRoundAndMovesWithSeat() {
        val own = "dm"
        val seats = (0..3).map { VoiceKeys.seatVariant(own, 0, it) }
        for (s in 0..3) assertEquals(seats[s], VoiceKeys.seatVariant(own, 0, s))
        assertEquals("dm", seats[0])
        assertNotEquals(seats[1], seats[2])
        assertNotEquals(seats[2], seats[3])
        assertNotEquals(seats[1], seats[3])
    }
}