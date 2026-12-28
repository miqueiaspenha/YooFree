package br.yoofree.app.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DecoderStrategyTest {
    @Test fun softwareOnlyNeverUsesHardware() {
        val s = DecoderStrategy(softwareOnly = true)
        for (attempt in 0..10) assertTrue(s.plan(attempt).software)
    }

    @Test fun softwareOnlyStillTriesEveryCsdLayout() {
        val s = DecoderStrategy(softwareOnly = true)
        assertEquals(CsdLayout.entries.toList(), (0..s.lastAttempt).map { s.plan(it).csd })
        assertEquals(1, s.next(0, noOutput = true))
        assertEquals(s.lastAttempt, s.next(s.lastAttempt, noOutput = false))
    }

    @Test fun defaultKeepsOriginalOrder() {
        val s = DecoderStrategy(softwareOnly = false)
        assertEquals(DecoderStrategy.Plan(CsdLayout.JOINED, false), s.plan(0))
        assertEquals(DecoderStrategy.Plan(CsdLayout.SEPARATE, false), s.plan(1))
        assertEquals(DecoderStrategy.Plan(CsdLayout.SEPARATE_NO_START_CODE, false), s.plan(2))
        assertEquals(DecoderStrategy.Plan(CsdLayout.SEPARATE, true), s.plan(3))
        assertFalse(s.plan(0).software)
    }

    @Test fun hardwareWithoutOutputJumpsToSoftware() {
        val s = DecoderStrategy(softwareOnly = false)
        assertTrue(s.plan(s.next(0, noOutput = true)).software)
        assertEquals(1, s.next(0, noOutput = false))
    }
}
