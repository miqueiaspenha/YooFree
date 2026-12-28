package br.yoofree.app.rtsp

import org.junit.Assert.assertEquals
import org.junit.Test
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketException
import java.net.SocketTimeoutException

class ConnectProblemTest {
    @Test fun password() {
        for (e in listOf(
            RtspClient.AuthRequired(),
            RuntimeException("SETUP failed: RTSP/1.0 401 Unauthorized (wrong password?)"),
            RuntimeException("SETUP failed:  (the camera closed the connection; is the password correct?)"),
            RuntimeException("SETUP failed: RTSP/1.0 401 (the camera requires a password over RTSP)"),
        )) assertEquals(e.message, ConnectProblem.PASSWORD, ConnectProblem.of(e))
    }

    @Test fun unreachable() {
        for (e in listOf(ConnectException(), NoRouteToHostException(), SocketTimeoutException()))
            assertEquals(ConnectProblem.UNREACHABLE, ConnectProblem.of(e))
    }

    @Test fun cameraAnsweredButFailed() {
        for (e in listOf(
            SocketException("Connection reset"),
            RuntimeException("stream stalled (25s without video)"),
            RuntimeException("SETUP failed: RTSP/1.0 404 Not Found (this SETUP URI does not exist in the firmware)"),
            // So sugere a senha como possibilidade: nao acusar o usuario.
            RuntimeException("SETUP failed:  (the camera closed the connection without answering; if it has a password, fill in the password field)"),
        )) assertEquals(e.message, ConnectProblem.CAMERA, ConnectProblem.of(e))
    }
}
