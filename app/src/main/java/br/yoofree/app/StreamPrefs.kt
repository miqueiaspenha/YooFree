package br.yoofree.app

import android.content.SharedPreferences

/**
 * Opcoes de video do fork. Lidas direto das preferencias ao criar cada sessao:
 * o app conecta sozinho ao abrir, antes de qualquer toque do usuario.
 */
internal object StreamPrefs {
    private const val KEY_SOFTWARE = "softwareDecoder"
    private const val KEY_SIMPLE = "simpleScreen"
    private const val KEY_MOVE = "allowMove"
    private const val KEY_TALK = "allowTalk"
    private const val KEY_LIGHT_SOUND = "lightSound"
    private const val KEY_LIGHT = "lightStream"

    fun softwareDecoder(prefs: SharedPreferences): Boolean = prefs.getBoolean(KEY_SOFTWARE, true)

    fun setSoftwareDecoder(prefs: SharedPreferences, on: Boolean) =
        prefs.edit().putBoolean(KEY_SOFTWARE, on).apply()

    /** Tela com poucos botoes, para quem so quer ver a camera. */
    fun simpleScreen(prefs: SharedPreferences): Boolean = prefs.getBoolean(KEY_SIMPLE, true)

    fun setSimpleScreen(prefs: SharedPreferences, on: Boolean) =
        prefs.edit().putBoolean(KEY_SIMPLE, on).apply()

    /** Tela simples: oferecer o botao que mostra as setas da camera. */
    fun allowMove(prefs: SharedPreferences): Boolean = prefs.getBoolean(KEY_MOVE, true)

    fun setAllowMove(prefs: SharedPreferences, on: Boolean) =
        prefs.edit().putBoolean(KEY_MOVE, on).apply()

    /** Oferecer o botao de falar pela camera. Desligado ate alguem pedir. */
    fun allowTalk(prefs: SharedPreferences): Boolean = prefs.getBoolean(KEY_TALK, false)

    fun setAllowTalk(prefs: SharedPreferences, on: Boolean) =
        prefs.edit().putBoolean(KEY_TALK, on).apply()

    /** Som no modo Leve: gasta uma segunda conexao, por isso comeca desligado. */
    fun lightSound(prefs: SharedPreferences): Boolean = prefs.getBoolean(KEY_LIGHT_SOUND, false)

    fun setLightSound(prefs: SharedPreferences, on: Boolean) =
        prefs.edit().putBoolean(KEY_LIGHT_SOUND, on).apply()

    /** true = Leve (transmissao secundaria); false = HD. */
    fun lightStream(prefs: SharedPreferences): Boolean = prefs.getBoolean(KEY_LIGHT, true)

    fun setLightStream(prefs: SharedPreferences, on: Boolean) =
        prefs.edit().putBoolean(KEY_LIGHT, on).apply()
}
