package br.yoofree.app.net

/**
 * Um comando em andamento e no maximo um esperando: o mais novo. A camera leva
 * ate 0,7 s por comando; com fila, ela seguia andando depois de soltar a seta.
 */
internal class LatestCommand<T : Any> {
    private var busy = false
    private var next: T? = null
    private var nextIsRepeat = false

    /**
     * true = ninguem esta enviando: quem chamou deve comecar a usar [take].
     * [repeat] = seta segurada; nao toma o lugar de um toque que ainda espera.
     */
    @Synchronized
    fun offer(command: T, repeat: Boolean = false): Boolean {
        if (!repeat || next == null) {
            next = command
            nextIsRepeat = repeat
        }
        if (busy) return false
        busy = true
        return true
    }

    /** Proximo comando, ou null quando acabou (e volta a ficar livre). */
    @Synchronized
    fun take(): T? {
        val command = next
        next = null
        if (command == null) busy = false
        return command
    }

    /** Soltou a seta: esquece a repeticao, mas nunca um toque ja dado. */
    @Synchronized
    fun dropRepeat() {
        if (nextIsRepeat) next = null
    }

    @Synchronized
    fun waiting(): T? = next
}
