package br.yoofree.app.net

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceProtocolTest {
    @Test
    fun `pacote tem tamanho little-endian e 12 bytes vazios`() {
        val p = VoiceProtocol.packet(ByteArray(320) { 7 })
        assertEquals(336, p.size)
        assertArrayEquals(byteArrayOf(0x24, 0x02, 0x4C, 0x01), p.copyOf(4))
        assertTrue(p.copyOfRange(4, 16).all { it == 0.toByte() })
        assertTrue(p.copyOfRange(16, 336).all { it == 7.toByte() })
    }

    @Test
    fun `leitura curta do microfone vira silencio no resto`() {
        val p = VoiceProtocol.packet(ByteArray(320) { 7 }, size = 100)
        assertEquals(7.toByte(), p[115])
        assertEquals(0.toByte(), p[116])
    }

    @Test
    fun `comandos seguem o formato que a camera aceitou`() {
        assertEquals(
            "USER_CMD_SET rtsp://camera/onvif0 RTSP/1.0\r\nCSeq: 8\r\n" +
                "Content-length: strlen(Content-type)\r\nContent-type: AudioCtlCmd:OPEN\r\n\r\n",
            String(VoiceProtocol.open("camera")),
        )
        assertTrue(String(VoiceProtocol.close("camera")).contains("onvif1 RTSP/1.0\r\nCSeq: 10\r\n"))
    }

    @Test
    fun `so 200 abre o canal`() {
        assertTrue(VoiceProtocol.accepted("RTSP/1.0 200 OK\r\nCSeq: 8\r\n\r\n"))
        assertFalse(VoiceProtocol.accepted("RTSP/1.0 405 Method Not Allowed\r\nCSeq: 200\r\n\r\n"))
        assertFalse(VoiceProtocol.accepted(""))
    }
}
