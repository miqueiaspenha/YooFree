package br.yoofree.app.net

/** Qual caminho RTSP pedir a camera (principal = HD, secundario = Leve). */
internal object StreamPath {
    private const val MAIN = "onvif1"
    private const val SECONDARY = "onvif2"
    private const val OKAM = "tcp/av0_0"

    /** [fallback] so existe no modo Leve: o que tentar se o Leve nao existir. */
    data class Choice(val path: String, val fallback: String? = null)

    /** Caminho digitado tem prioridade; portas O-KAM mantem o caminho delas. */
    fun choose(addr: NetAddress, light: Boolean): Choice = when {
        addr.path != null -> Choice(addr.path)
        addr.port == 10554 || addr.port == 10555 -> Choice(OKAM)
        light -> Choice(SECONDARY, fallback = MAIN)
        else -> Choice(MAIN)
    }

    /**
     * A trilha aceita pela camera e mesmo a do caminho pedido? [describedUrl] e
     * a trilha que o SDP desse caminho anunciou (pode ter outro formato).
     */
    fun isRequested(target: String, baseUrl: String, describedUrl: String?, fallbackUrl: String): Boolean = when {
        isUnder(target, baseUrl) -> true
        isUnder(target, fallbackUrl) -> false
        else -> target == describedUrl
    }

    private fun isUnder(url: String, base: String) = url == base || url.startsWith("$base/")

    /** No modo Leve, imagem deste tamanho e a transmissao HD com outro nome. */
    fun isHeavy(width: Int, height: Int): Boolean = minOf(width, height) >= 720
}
