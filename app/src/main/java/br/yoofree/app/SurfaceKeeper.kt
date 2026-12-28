package br.yoofree.app

import android.graphics.SurfaceTexture
import android.view.Surface
import android.view.TextureView

/**
 * Guarda a area de video entre uma TextureView e a seguinte.
 *
 * Girar a tela recria a Activity e a TextureView. Se a SurfaceTexture morresse
 * junto, o codec teria de ser refeito e a tela ficaria preta ate o proximo
 * quadro-chave (segundos). Mora no ViewModel; usar so na thread principal.
 */
internal class SurfaceKeeper {
    private var texture: SurfaceTexture? = null
    private var surface: Surface? = null
    /** View que esta mostrando [texture] agora (null = nenhuma). */
    private var owner: TextureView? = null

    /** Liga [view] a area guardada, ou guarda a que ela criar. */
    fun attach(view: TextureView, onReady: (Surface) -> Unit) {
        view.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
            override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                if (owner == null) texture?.release()
                texture = st
                owner = view
                onReady(Surface(st).also { surface = it })
            }

            override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {}

            /** false = nao destruir: a proxima TextureView vai reaproveitar. */
            override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                if (owner === view) owner = null
                return texture !== st
            }

            override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
        }
        val kept = texture ?: return
        owner = view
        view.setSurfaceTexture(kept)
        // Com textura pronta o Android nao chama onSurfaceTextureAvailable.
        // post: estamos no meio da composicao e onReady muda estado da tela.
        view.post { if (owner === view) surface?.let(onReady) }
    }

    /** Fim do ViewModel. Se ainda ha view na tela, ela libera a textura. */
    fun release() {
        val t = texture
        texture = null
        surface = null
        if (owner == null) t?.release()
        owner = null
    }
}
