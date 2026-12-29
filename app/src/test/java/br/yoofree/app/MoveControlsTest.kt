package br.yoofree.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MoveControlsTest {
    private var armed = false
    private var arms = 0

    private fun controls(allowed: Boolean = true) =
        MoveControls(allowed, arm = { armed = true; arms++ }, disarm = { armed = false })

    @Test
    fun `comeca fechado e abre com contagem`() {
        val c = controls()
        assertFalse(c.open)
        c.open()
        assertTrue(c.open)
        assertTrue(armed)
    }

    @Test
    fun `fechar cancela a contagem`() {
        val c = controls()
        c.open()
        c.close()
        assertFalse(c.open)
        assertFalse(armed)
    }

    @Test
    fun `usar uma seta recomeca a contagem`() {
        val c = controls()
        c.open()
        c.tapped()
        assertTrue(arms == 2)
    }

    @Test
    fun `segurar pausa a contagem e soltar recomeca`() {
        val c = controls()
        c.open()
        c.holdStarted()
        assertFalse(armed)
        c.tapped()
        assertFalse(armed)
        c.holdEnded()
        assertTrue(armed)
    }

    @Test
    fun `soltar depois de fechado nao reabre nem conta`() {
        val c = controls()
        c.open()
        c.holdStarted()
        c.close()
        c.holdEnded()
        assertFalse(c.open)
        assertFalse(armed)
    }

    @Test
    fun `proibido nao abre, e proibir fecha`() {
        val blocked = controls(allowed = false)
        blocked.open()
        assertFalse(blocked.open)

        val c = controls()
        c.open()
        c.allow(false)
        assertFalse(c.open)
        assertFalse(armed)
    }
}
