package br.yoofree.app.media

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import br.yoofree.app.diag.YooLog
import br.yoofree.app.net.VoiceProtocol
import java.io.InputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.Executors

/**
 * Uma fala pelo alto-falante da camera: abre o canal, liga o microfone e envia
 * ate [stop]. O microfone so existe entre o canal aberto e o [stop].
 *
 * Quem chama ja tem a permissao RECORD_AUDIO. Os avisos saem da thread de voz.
 */
internal class VoiceTalk(
    private val host: String,
    private val port: Int,
    /** Microfone ligado: pode falar. */
    private val onReady: () -> Unit,
    private val onFailed: () -> Unit,
) {
    @Volatile private var stopped = false

    fun start() = worker.execute(::run)

    fun stop() {
        stopped = true
    }

    private fun run() {
        if (stopped) return
        try {
            Socket().use { socket ->
                socket.tcpNoDelay = true
                socket.soTimeout = TIMEOUT_MS
                socket.connect(InetSocketAddress(host, port), TIMEOUT_MS)
                val out = socket.getOutputStream()
                out.write(VoiceProtocol.open(host))
                val answer = readAnswer(socket.getInputStream())
                if (!VoiceProtocol.accepted(answer)) {
                    error("camera recusou: ${answer.lineSequence().first().trim()}")
                }
                try {
                    val sent = record { out.write(it) }
                    YooLog.add("INFO", "VOZ", "fala encerrada; $sent pacotes")
                    // A camera ainda toca o que guardou; fechar ja cortaria o fim.
                    if (sent > 0) Thread.sleep(TAIL_MS)
                } finally {
                    out.write(VoiceProtocol.close(host))
                    runCatching { readAnswer(socket.getInputStream()) }
                }
            }
        } catch (t: Throwable) {
            YooLog.add("WARN", "VOZ", "falha na voz: ${t.javaClass.simpleName}")
            if (!stopped) onFailed()
        }
    }

    @SuppressLint("MissingPermission")
    private fun record(send: (ByteArray) -> Unit): Int {
        if (stopped) return 0
        val min = AudioRecord.getMinBufferSize(
            VoiceProtocol.SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
        )
        // VOICE_COMMUNICATION liga o corte de eco e de ruido do aparelho.
        val mic = AudioRecord(
            MediaRecorder.AudioSource.VOICE_COMMUNICATION, VoiceProtocol.SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
            maxOf(min, VoiceProtocol.CHUNK * 10),
        )
        var sent = 0
        try {
            check(mic.state == AudioRecord.STATE_INITIALIZED) { "microfone indisponivel" }
            mic.startRecording()
            check(mic.recordingState == AudioRecord.RECORDSTATE_RECORDING) { "microfone ocupado" }
            // Reserva de silencio: cobre as variacoes do Wi-Fi sem picotar.
            repeat(LEAD_PACKETS) { send(VoiceProtocol.packet(ByteArray(0))) }
            onReady()
            val pcm = ByteArray(VoiceProtocol.CHUNK)
            while (!stopped) {
                val n = mic.read(pcm, 0, pcm.size)
                check(n >= 0) { "leitura do microfone: $n" }
                if (n > 0) {
                    send(VoiceProtocol.packet(pcm, n))
                    sent++
                }
            }
        } finally {
            runCatching { mic.stop() }
            mic.release()
        }
        return sent
    }

    private fun readAnswer(input: InputStream): String {
        val sb = StringBuilder()
        while (!sb.endsWith("\r\n\r\n") && sb.length < 2048) {
            val b = input.read()
            if (b < 0) break
            sb.append(b.toChar())
        }
        return sb.toString()
    }

    private companion object {
        const val TIMEOUT_MS = 3000
        const val TAIL_MS = 500L
        const val LEAD_PACKETS = 10 // 200 ms

        /** Uma fala por vez: o CLOSE de uma nao pode cair em cima da seguinte. */
        val worker = Executors.newSingleThreadExecutor { r ->
            Thread(r, "voz").apply { isDaemon = true }
        }
    }
}
