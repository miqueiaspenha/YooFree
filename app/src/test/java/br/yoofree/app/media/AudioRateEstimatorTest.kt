package br.yoofree.app.media

import org.junit.Assert.assertEquals
import org.junit.Test

class AudioRateEstimatorTest {
    private var now = 0L

    /** Envia [ms] de audio em pacotes de [size] na taxa [rate], com atraso irregular. */
    private fun AudioRateEstimator.play(rate: Int, size: Int, ms: Int): Int {
        val start = now
        val packets = ms * rate / 1000 / size
        for (i in 1..packets) {
            now = start + i * size * 1000L / rate
            onPacket(size, now + if (i % 3 == 0) 40 else 0)
        }
        return this.rate
    }

    @Test fun undecidedUntilOneSecond() {
        val e = AudioRateEstimator()
        assertEquals(0, e.onPacket(512, 0))
        assertEquals(0, e.play(16_000, 512, 800))
    }

    @Test fun detectsRateForAnyPacketSize() {
        for (rate in listOf(8_000, 16_000)) for (size in listOf(160, 320, 512, 1024)) {
            now = 0
            assertEquals("$rate/$size", rate, AudioRateEstimator().play(rate, size, 2_000))
        }
    }

    @Test fun recoversFromInitialBurst() {
        now = 0
        val e = AudioRateEstimator()
        repeat(20) { e.onPacket(320, 0) } // 0,8 s acumulados de uma vez
        assertEquals(16_000, e.play(8_000, 320, 1_500))
        assertEquals(8_000, e.play(8_000, 320, 8_000))
    }

    @Test fun networkGapDoesNotChangeRate() {
        now = 0
        val e = AudioRateEstimator()
        e.play(16_000, 512, 2_000)
        repeat(5) {
            now += 2_000
            assertEquals(16_000, e.play(16_000, 512, 1_000))
        }
    }

    @Test fun resetMeasuresAgain() {
        now = 0
        val e = AudioRateEstimator()
        e.play(16_000, 512, 2_000)
        e.reset()
        assertEquals(0, e.rate)
        assertEquals(8_000, e.play(8_000, 160, 2_000))
    }
}
