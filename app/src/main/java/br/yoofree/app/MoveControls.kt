package br.yoofree.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Setas da tela simples: so aparecem quando pedidas e somem sozinhas sem uso,
 * para ninguem desvirar a camera sem querer. Usar so na thread principal.
 *
 * [arm] (re)inicia a contagem que termina em [close]; [disarm] a cancela.
 */
internal class MoveControls(
    allowed: Boolean,
    private val arm: () -> Unit,
    private val disarm: () -> Unit,
) {
    /** Opcao "Permitir mover a camera": desligada, nem o botao aparece. */
    var allowed by mutableStateOf(allowed)
        private set
    var open by mutableStateOf(false)
        private set

    fun allow(on: Boolean) {
        allowed = on
        if (!on) close()
    }

    fun open() {
        if (!allowed) return
        open = true
        arm()
    }

    fun close() {
        disarm()
        open = false
    }

    /** Dedo segurando uma seta: elas nao podem sumir debaixo dele. */
    fun holdStarted() {
        if (!open) return
        disarm()
    }

    fun holdEnded() {
        if (open) arm()
    }
}
