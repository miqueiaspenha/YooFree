package br.yoofree.app.rtsp

import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/** Motivo de uma falha de conexao, no nivel que um leigo consegue resolver. */
enum class ConnectProblem {
    /** Senha faltando ou errada. */
    PASSWORD,
    /** A camera nao foi alcancada: Wi-Fi errado ou camera desligada. */
    UNREACHABLE,
    /** A camera respondeu, mas o video nao abriu. */
    CAMERA;

    companion object {
        /** Trechos das mensagens de RtspClient.fail que apontam para a senha. */
        private val PASSWORD_HINTS =
            listOf("wrong password", "password correct", "requires a password", "password required")

        fun of(cause: Throwable): ConnectProblem {
            val msg = cause.message.orEmpty()
            return when {
                cause is RtspClient.AuthRequired -> PASSWORD
                PASSWORD_HINTS.any { msg.contains(it, ignoreCase = true) } -> PASSWORD
                cause is ConnectException || cause is NoRouteToHostException ||
                    cause is SocketTimeoutException || cause is UnknownHostException -> UNREACHABLE
                else -> CAMERA
            }
        }
    }
}
