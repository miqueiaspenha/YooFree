package br.yoofree.app.net

/**
 * Folga do motor vertical: ao trocar entre subir e descer, os primeiros [size]
 * comandos so vencem a folga e a imagem nao se mexe (medido no firmware
 * 40.01.27). Aqui fica a posicao dentro dela, de 0 (encostado para descer) a
 * [size] (encostado para subir).
 *
 * No comeco a posicao e desconhecida, por isso um intervalo. [missing] usa o
 * menor valor possivel: melhor faltar um passo do que a camera passar do ponto.
 */
internal class TiltSlack(private val size: Int = 4) {
    private var low = 0
    private var high = size

    /** Comandos extras antes de [command] mover a imagem. */
    @Synchronized
    fun missing(command: String): Int = when (command) {
        "UP" -> size - high
        "DOWN" -> low
        else -> 0
    }

    @Synchronized
    fun sent(command: String) {
        val step = when (command) {
            "UP" -> 1
            "DOWN" -> -1
            else -> return
        }
        low = (low + step).coerceIn(0, size)
        high = (high + step).coerceIn(0, size)
    }

    companion object {
        private val byHost = HashMap<String, TiltSlack>()

        /** A folga e da camera, nao da conexao: sobrevive a reconectar. */
        @Synchronized
        fun of(host: String): TiltSlack = byHost.getOrPut(host) { TiltSlack() }
    }
}
