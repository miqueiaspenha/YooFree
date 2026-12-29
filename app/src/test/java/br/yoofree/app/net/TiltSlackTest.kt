package br.yoofree.app.net

import org.junit.Assert.assertEquals
import org.junit.Test

class TiltSlackTest {
    private fun TiltSlack.send(command: String, times: Int) = repeat(times) { sent(command) }

    @Test
    fun `sem saber a posicao nao compensa`() {
        val s = TiltSlack(3)
        assertEquals(0, s.missing("UP"))
        assertEquals(0, s.missing("DOWN"))
    }

    @Test
    fun `trocar de sentido pede a folga inteira`() {
        val s = TiltSlack(3)
        s.send("DOWN", 5)
        assertEquals(0, s.missing("DOWN"))
        assertEquals(3, s.missing("UP"))
        s.send("UP", 4)
        assertEquals(0, s.missing("UP"))
        assertEquals(3, s.missing("DOWN"))
    }

    @Test
    fun `troca no meio da folga desconta o que ja andou`() {
        val s = TiltSlack(3)
        s.send("DOWN", 3)
        s.send("UP", 1)
        assertEquals(2, s.missing("UP"))
        assertEquals(1, s.missing("DOWN"))
    }

    @Test
    fun `lados nao mudam nada`() {
        val s = TiltSlack(3)
        s.send("DOWN", 3)
        s.send("LEFT", 2)
        assertEquals(0, s.missing("LEFT"))
        assertEquals(3, s.missing("UP"))
    }
}
