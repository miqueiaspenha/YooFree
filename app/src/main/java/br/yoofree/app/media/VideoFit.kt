package br.yoofree.app.media

/** Encaixa o video na tela sem deformar (barras pretas onde sobrar). */
internal object VideoFit {
    /**
     * Tamanho com que o video aparece NA TELA, sem zoom. [rotation] em graus:
     * com 90/270 a largura do video fica na vertical. Tamanho do video ainda
     * desconhecido (0) = ocupa tudo.
     */
    fun shown(viewW: Float, viewH: Float, videoW: Int, videoH: Int, rotation: Int): Pair<Float, Float> {
        if (viewW <= 0f || viewH <= 0f || videoW <= 0 || videoH <= 0) return viewW to viewH
        val swapped = isSwapped(rotation)
        val w = (if (swapped) videoH else videoW).toFloat()
        val h = (if (swapped) videoW else videoH).toFloat()
        val k = minOf(viewW / w, viewH / h)
        return w * k to h * k
    }

    /**
     * Escala X/Y a aplicar na TextureView, que ocupa a area toda e estica o
     * video. Vale nos eixos dela, ou seja, antes da rotacao.
     */
    fun scale(viewW: Float, viewH: Float, videoW: Int, videoH: Int, rotation: Int): Pair<Float, Float> {
        if (viewW <= 0f || viewH <= 0f || videoW <= 0 || videoH <= 0) return 1f to 1f
        val (w, h) = shown(viewW, viewH, videoW, videoH, rotation)
        return if (isSwapped(rotation)) h / viewW to w / viewH else w / viewW to h / viewH
    }

    private fun isSwapped(rotation: Int) = rotation == 90 || rotation == 270
}
