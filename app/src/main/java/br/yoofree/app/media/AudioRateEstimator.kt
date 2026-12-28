package br.yoofree.app.media

/**
 * Descobre se o G.711 da camera e de 8 ou 16 kHz contando quantas amostras
 * chegam por segundo (cada byte e uma amostra). Os timestamps RTP nao servem:
 * o tamanho do pacote varia por firmware e o relogio deles e irregular.
 *
 * Sem Android, para poder ser testada. Nao e thread-safe.
 */
internal class AudioRateEstimator {
    /** 0 = ainda medindo. */
    var rate = 0
        private set

    private var windowStart = -1L
    private var lastPacket = 0L
    private var samples = 0L
    private var disagreements = 0

    /** Registra um pacote recebido em [nowMs] e devolve a taxa (0 = medindo). */
    fun onPacket(size: Int, nowMs: Long): Int {
        if (windowStart < 0 || nowMs - lastPacket > MAX_GAP_MS) {
            // O 1o pacote so marca o inicio: ele cobre o tempo ANTES dele.
            restart(nowMs)
            return rate
        }
        lastPacket = nowMs
        samples += size
        val elapsed = nowMs - windowStart
        if (elapsed < if (rate == 0) FIRST_WINDOW_MS else CHECK_WINDOW_MS) return rate

        val measured = if (samples * 1000 / elapsed >= THRESHOLD) 16_000 else 8_000
        if (rate == 0) {
            rate = measured
        } else if (measured == rate) {
            disagreements = 0
        } else if (++disagreements >= 2) {
            // Uma rajada no inicio pode enganar a 1a medida; duas seguidas nao.
            rate = measured
            disagreements = 0
        }
        restart(nowMs)
        return rate
    }

    fun reset() {
        rate = 0
        windowStart = -1L
        samples = 0
        disagreements = 0
    }

    private fun restart(nowMs: Long) {
        windowStart = nowMs
        lastPacket = nowMs
        samples = 0
    }

    private companion object {
        const val FIRST_WINDOW_MS = 1_000L
        const val CHECK_WINDOW_MS = 3_000L
        /** Buraco na rede: a janela nao vale mais. */
        const val MAX_GAP_MS = 500L
        const val THRESHOLD = 12_000L
    }
}
