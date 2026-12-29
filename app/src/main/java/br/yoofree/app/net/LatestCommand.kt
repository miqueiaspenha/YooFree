package br.yoofree.app.net

/**
 * Um comando em andamento e no maximo um esperando: o mais novo. A camera leva
 * ate 0,7 s por comando; com fila, ela seguia andando depois de soltar a seta.
 */
internal class LatestCommand<T : Any> {
    private var busy = false
    private var next: T? = null

    /** true = ninguem esta enviando: quem chamou deve comecar a usar [take]. */
    @Synchronized
    fun offer(command: T): Boolean {
        next = command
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

    /** Esquece o que ainda nao foi enviado. */
    @Synchronized
    fun clear() {
        next = null
    }
}
