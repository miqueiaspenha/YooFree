package br.yoofree.app.media

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.SystemClock
import android.util.Log
import br.yoofree.app.diag.YooLog

/**
 * Toca o audio RTP das cameras Yoosee/GW.
 *
 * O audio chega multiplexado no RTP do video (payload type 8 = G.711 A-law,
 * 0 = mu-law) ou num canal intercalado proprio. Nao existe MediaCodec para
 * G.711, entao decodificamos para PCM 16-bit na mao.
 *
 * A taxa de amostragem varia por modelo (firmwares medidos: 8 kHz e 16 kHz).
 * Como essas cameras nao entregam SDP, medimos quantas amostras chegam por
 * segundo (AudioRateEstimator). O AudioTrack so nasce depois dessa medida:
 * criado antes, ficaria preso na taxa errada (voz grave e picotada).
 */
class AudioPlayer {
    private val lock = Any()
    private var track: AudioTrack? = null
    private var sampleRate = 0
    private val estimator = AudioRateEstimator()

    @Volatile var enabled: Boolean = true

    /** Mudo enquanto alguem fala, sem perder a taxa ja medida. */
    @Volatile var muted: Boolean = false
        set(value) {
            field = value
            synchronized(lock) { runCatching { track?.setVolume(if (value) 0f else 1f) } }
        }

    fun feed(payload: ByteArray, payloadType: Int, rtpTimestamp: Long) {
        if (!enabled || payload.isEmpty()) return
        if (payloadType != PT_PCMA && payloadType != PT_PCMU) return
        if (!updateRate(payload.size) || muted) return
        val pcm = when (payloadType) {
            PT_PCMA -> alawToPcm(payload)
            PT_PCMU -> ulawToPcm(payload)
            else -> return
        }
        val t = trackOrCreate() ?: return
        try {
            if (t.playState != AudioTrack.PLAYSTATE_PLAYING) t.play()
            t.write(pcm, 0, pcm.size, AudioTrack.WRITE_NON_BLOCKING)
        } catch (t2: Throwable) {
            Log.e(TAG, "falha ao escrever audio", t2)
        }
    }

    /** false = ainda medindo; o audio desse comeco e descartado. */
    private fun updateRate(size: Int): Boolean = synchronized(lock) {
        val rate = estimator.onPacket(size, SystemClock.elapsedRealtime())
        if (rate != sampleRate) {
            Log.i(TAG, "taxa de audio medida: $rate Hz")
            YooLog.add("INFO", "AUD", "taxa de audio medida: $rate Hz")
            releaseTrack()
            sampleRate = rate
        }
        rate != 0
    }

    fun release() {
        synchronized(lock) {
            releaseTrack()
            sampleRate = 0
            estimator.reset()
        }
    }

    /** Chamado com o lock. */
    private fun releaseTrack() {
        runCatching { track?.stop() }
        runCatching { track?.release() }
        track = null
    }

    private fun trackOrCreate(): AudioTrack? = synchronized(lock) {
        val rate = sampleRate
        if (rate == 0) return null // release() no meio do caminho
        track ?: runCatching {
            val minBuf = AudioTrack.getMinBufferSize(
                rate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(rate / 2)
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(rate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        }.onFailure { Log.e(TAG, "nao foi possivel criar AudioTrack", it) }
            .getOrNull()?.also { track = it }
    }

    private fun alawToPcm(src: ByteArray): ShortArray {
        val out = ShortArray(src.size)
        for (i in src.indices) out[i] = alawToPcm16(src[i].toInt() and 0xFF)
        return out
    }

    private fun ulawToPcm(src: ByteArray): ShortArray {
        val out = ShortArray(src.size)
        for (i in src.indices) out[i] = ulawToPcm16(src[i].toInt() and 0xFF)
        return out
    }

    private companion object {
        const val TAG = "YooFree-AUD"
        const val PT_PCMU = 0
        const val PT_PCMA = 8

        fun alawToPcm16(aLaw: Int): Short {
            val a = aLaw xor 0x55
            var t = (a and 0x0F) shl 4
            val seg = (a and 0x70) shr 4
            when (seg) {
                0 -> t += 8
                1 -> t += 0x108
                else -> {
                    t += 0x108
                    t = t shl (seg - 1)
                }
            }
            return (if ((a and 0x80) != 0) t else -t).toShort()
        }

        fun ulawToPcm16(uLaw: Int): Short {
            val u = uLaw.inv() and 0xFF
            var t = ((u and 0x0F) shl 3) + 0x84
            t = t shl ((u and 0x70) shr 4)
            return (if ((u and 0x80) != 0) (0x84 - t) else (t - 0x84)).toShort()
        }
    }
}
