package br.yoofree.app.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LatestCommandTest {
    @Test
    fun `enquanto envia guarda so o mais novo`() {
        val box = LatestCommand<String>()
        assertTrue(box.offer("LEFT"))
        assertEquals("LEFT", box.take())
        assertFalse(box.offer("LEFT"))
        assertFalse(box.offer("LEFT"))
        assertFalse(box.offer("STOP"))
        assertEquals("STOP", box.take())
        assertNull(box.take())
    }

    @Test
    fun `soltar a seta descarta o que nao saiu`() {
        val box = LatestCommand<String>()
        box.offer("UP")
        box.take()
        box.offer("UP")
        box.clear()
        assertNull(box.take())
    }

    @Test
    fun `depois de esvaziar volta a aceitar`() {
        val box = LatestCommand<String>()
        box.offer("UP")
        box.take()
        box.take()
        assertTrue(box.offer("DOWN"))
        assertEquals("DOWN", box.take())
    }
}
