package br.yoofree.app.media

/** Como o CSD (VPS/SPS/PPS) vai para o MediaCodec; fabricantes divergem. */
internal enum class CsdLayout { JOINED, SEPARATE, SEPARATE_NO_START_CODE }

/**
 * Escolha de CSD e de decodificador para cada tentativa. Sem Android, para
 * poder ser testada.
 *
 * Com [softwareOnly], TODAS as tentativas usam software e so o CSD varia: o
 * hardware nunca e tocado. Sem ele, vale a ordem original (hardware nas tres
 * variantes de CSD e, por ultimo, software).
 */
internal class DecoderStrategy(val softwareOnly: Boolean) {

    data class Plan(val csd: CsdLayout, val software: Boolean)

    private val plans: List<Plan> =
        if (softwareOnly) CsdLayout.entries.map { Plan(it, software = true) }
        else CsdLayout.entries.map { Plan(it, software = false) } +
            Plan(CsdLayout.SEPARATE, software = true)

    val lastAttempt: Int get() = plans.lastIndex

    fun plan(attempt: Int): Plan = plans[attempt.coerceIn(0, lastAttempt)]

    /**
     * Proxima tentativa depois de uma falha. [noOutput] = o decodificador
     * aceitou os dados e nao devolveu quadro: no hardware, trocar o CSD nao
     * ajuda, entao pula direto para o software.
     */
    fun next(attempt: Int, noOutput: Boolean): Int =
        if (noOutput && !softwareOnly) lastAttempt
        else minOf(attempt + 1, lastAttempt)
}
