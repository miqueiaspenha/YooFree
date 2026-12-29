package br.yoofree.app.net

/**
 * Canal de voz das cameras Yoosee, pela mesma porta do RTSP. Formato descoberto
 * pelo projeto yoosee-intercom (realldz, MIT) e confirmado no firmware 40.01.27.
 *
 * Tres detalhes fora do padrao: o texto do Content-length e literal, o tamanho
 * do pacote vai em little-endian e o som e PCM puro de 16 bits a 8 kHz.
 */
internal object VoiceProtocol {
    const val SAMPLE_RATE = 8000
    /** Bytes de som por pacote: 20 ms. */
    const val CHUNK = 320
    private const val PADDING = 12
    private const val HEADER = 4

    fun open(host: String) = command(host, "onvif0", 8, "OPEN")

    fun close(host: String) = command(host, "onvif1", 10, "CLOSE")

    private fun command(host: String, path: String, seq: Int, action: String): ByteArray =
        ("USER_CMD_SET rtsp://$host/$path RTSP/1.0\r\n" +
            "CSeq: $seq\r\n" +
            "Content-length: strlen(Content-type)\r\n" +
            "Content-type: AudioCtlCmd:$action\r\n\r\n").toByteArray(Charsets.US_ASCII)

    fun accepted(response: String): Boolean =
        response.lineSequence().first().trim().split(' ').getOrNull(1) == "200"

    /** Pacote pronto para envio; [pcm] tem [CHUNK] bytes, ou menos no fim. */
    fun packet(pcm: ByteArray, size: Int = pcm.size): ByteArray {
        val length = PADDING + CHUNK
        val out = ByteArray(HEADER + length)
        out[0] = '$'.code.toByte()
        out[1] = 2
        out[2] = (length and 0xFF).toByte()
        out[3] = (length shr 8).toByte()
        pcm.copyInto(out, HEADER + PADDING, 0, size.coerceIn(0, CHUNK))
        return out
    }
}
