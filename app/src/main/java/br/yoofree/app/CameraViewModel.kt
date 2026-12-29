package br.yoofree.app

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.view.Surface
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import br.yoofree.app.diag.YooLog
import br.yoofree.app.media.VideoFit
import br.yoofree.app.net.LanScanner
import br.yoofree.app.net.NetAddress
import br.yoofree.app.media.VoiceTalk
import br.yoofree.app.net.StreamPath
import br.yoofree.app.rtsp.ConnectProblem

/**
 * Guarda a sessao da camera fora da Activity, para sobreviver a rotacao de tela
 * (a Activity recria na rotacao; o stream continua aqui).
 */
class CameraViewModel(app: Application) : AndroidViewModel(app) {

    private val res = app.resources
    private val prefs = app.getSharedPreferences("yoofree", Context.MODE_PRIVATE)

    /** Endereco/senha persistidos: sobrevivem ao processo ser morto (TV boxes). */
    var host by mutableStateOf(prefs.getString("host", "") ?: "")
    var password by mutableStateOf(prefs.getString("pass", "") ?: "")
    var status by mutableStateOf(res.getString(R.string.status_stopped))
    var connected by mutableStateOf(false)
    /** Ha video de verdade na tela (primeiro frame decodificado). */
    var streaming by mutableStateOf(false)
    var recording by mutableStateOf(false)
    var zoom by mutableStateOf(1.0f)
    val zoomed: Boolean get() = zoom > 1.01f
    var offsetX by mutableStateOf(0f)
    var offsetY by mutableStateOf(0f)
    var rotation by mutableStateOf(0)
    var scanning by mutableStateOf(false)
    var foundHosts by mutableStateOf(listOf<String>())
    /** Mute persistido (issue #64): sobrevive ao processo ser morto. */
    var audioOn by mutableStateOf(prefs.getBoolean("audioOn", true))

    /** Decodificar por software: ja lido aqui, antes da auto-conexao. */
    var softwareDecoder by mutableStateOf(StreamPrefs.softwareDecoder(prefs))
        private set
    /** true = Leve, false = HD. Tambem lido antes da auto-conexao. */
    var lightStream by mutableStateOf(StreamPrefs.lightStream(prefs))
        private set
    var simpleScreen by mutableStateOf(StreamPrefs.simpleScreen(prefs))
        private set
    /** Explicacao da ultima falha, sem termos tecnicos (null = nenhuma). */
    var problem by mutableStateOf<String?>(null)
        private set
    /** A camera esta mandando som nesta conexao. */
    var hasSound by mutableStateOf(false)
        private set
    /** No Leve sem som proprio, da para ouvir por uma segunda conexao. */
    private var sideSoundOffered by mutableStateOf(false)
    private var lightSound by mutableStateOf(StreamPrefs.lightSound(prefs))
    /** Ha o que ligar no botao de som. */
    val canHear: Boolean get() = hasSound || sideSoundOffered
    val soundOn: Boolean get() = if (hasSound) audioOn else lightSound
    private val offerSideSound = Runnable {
        if (!connected || hasSound) return@Runnable
        sideSoundOffered = true
        if (lightSound) session?.setSideAudio(true)
    }

    /** Seta que a camera ainda esta cumprindo (null = nenhuma). */
    var moving by mutableStateOf<String?>(null)
        private set
    /** Aviso fixo sobre o video ("" = nenhum). */
    var warning by mutableStateOf("")

    init {
        // Restauracao do ultimo endereco salvo: em TV box o app morre no
        // reboot e precisa voltar conectado sem ninguem digitar nada.
        if (host.isNotBlank()) {
            YooLog.add("INFO", "SES", "endereco restaurado dos prefs: ${safeHost()}")
        }
    }

    /**
     * Auto-conexao: conecta se ha endereco salvo e nenhuma sessao viva.
     * Chamado quando a superfice de video fica pronta (setSurface).
     */
    fun tryAutoConnect() {
        if (connected) return
        if (host.isBlank() || NetAddress.parse(host) == null) return
        YooLog.add("INFO", "SES", "auto-conexao com endereco salvo ${safeHost()}")
        toggleConnection()
    }

    /** Câmera de cabeça pra baixo: inverte os comandos PTZ. */
    var ptzInvert by mutableStateOf(false)
    /** auto / rtsp / onvif (issue #31). */
    var ptzMode by mutableStateOf("auto")
    /** 3+ quedas em 10 min: sugere liberar o app da economia de bateria. */
    var batteryHint by mutableStateOf(false)
    private val dropTimes = ArrayDeque<Long>()

    // Tamanho do quadro do video na tela (nao e estado de UI: so geometria).
    var viewW = 0f
        private set
    var viewH = 0f
        private set
    /** Tamanho real do video (largura x altura); 0 = ainda desconhecido. */
    var videoSize by mutableStateOf(0 to 0)
        private set

    fun setViewSize(w: Float, h: Float) {
        viewW = w
        viewH = h
        clampOffset()
    }

    private var scanner: LanScanner? = null
    private val main = Handler(Looper.getMainLooper())

    /** Setas da tela simples: escondidas ate alguem pedir. */
    internal val move = MoveControls(
        allowed = StreamPrefs.allowMove(prefs),
        arm = { main.removeCallbacks(moveTimeout); main.postDelayed(moveTimeout, MOVE_IDLE_MS) },
        disarm = { main.removeCallbacks(moveTimeout) },
    )
    private val moveTimeout: Runnable = Runnable { move.close() }

    private var session: CameraSession? = null
    /**
     * Numero da sessao atual. Callbacks de uma sessao antiga chegam depois da
     * troca e, sem isto, derrubariam a sessao nova.
     */
    private var sessionGen = 0
    private val reconnectTask = Runnable { if (!connected) toggleConnection() }
    private var currentSurface: Surface? = null
    internal val surfaceKeeper = SurfaceKeeper()
    @Volatile private var foreground = true

    /** Para logs: sem usuario, senha nem caminho do endereco digitado. */
    private fun safeHost(): String = NetAddress.parse(host)?.display ?: "(endereco invalido)"

    fun setSurface(surface: Surface?) {
        currentSurface = surface
        session?.setSurface(surface)
    }

    fun changeSimpleScreen(on: Boolean) {
        simpleScreen = on
        StreamPrefs.setSimpleScreen(prefs, on)
    }

    enum class Talk { OFF, OPENING, ON }

    /** Botao "Segurar para falar". ON = microfone ligado. */
    var talk by mutableStateOf(Talk.OFF)
        private set
    var talkAllowed by mutableStateOf(StreamPrefs.allowTalk(prefs))
        private set
    private var voice: VoiceTalk? = null
    private val unmute = Runnable { session?.setAudioMuted(false) }

    fun changeAllowTalk(on: Boolean) {
        talkAllowed = on
        StreamPrefs.setAllowTalk(prefs, on)
        if (!on) stopTalk()
    }

    /** Dedo no botao; a tela ja conferiu a permissao do microfone. */
    fun startTalk() {
        val addr = NetAddress.parse(host) ?: return
        if (!connected || !talkAllowed || voice != null) return
        main.removeCallbacks(unmute)
        session?.setAudioMuted(true)
        talk = Talk.OPENING
        lateinit var v: VoiceTalk
        v = VoiceTalk(
            addr.host, addr.port,
            onReady = { main.post { if (voice === v) talk = Talk.ON } },
            onFailed = {
                main.post {
                    if (voice === v) {
                        stopTalk()
                        toast(R.string.talk_failed)
                    }
                }
            },
        )
        voice = v
        v.start()
    }

    fun stopTalk() {
        val v = voice ?: return
        v.stop()
        voice = null
        talk = Talk.OFF
        // O fim da fala ainda sai na camera e voltaria como eco.
        main.postDelayed(unmute, TALK_ECHO_MS)
    }

    fun toast(message: Int) =
        Toast.makeText(getApplication(), message, Toast.LENGTH_LONG).show()

    fun changeAllowMove(on: Boolean) {
        move.allow(on)
        StreamPrefs.setAllowMove(prefs, on)
    }

    /** Botao "Salvar e conectar" das configuracoes. */
    fun connectWithNewAddress() {
        if (connected) reconnect() else toggleConnection()
    }

    private fun describe(p: ConnectProblem): String = res.getString(
        when (p) {
            ConnectProblem.PASSWORD -> R.string.problem_password
            ConnectProblem.UNREACHABLE ->
                if (onLocalNetwork()) R.string.problem_camera_off else R.string.problem_wifi
            ConnectProblem.CAMERA -> R.string.problem_camera
        }
    )

    /** Wi-Fi, cabo ou VPN: so com dados moveis a camera nunca e alcancada. */
    private fun onLocalNetwork(): Boolean {
        val cm = getApplication<Application>()
            .getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val caps = runCatching { cm.getNetworkCapabilities(cm.activeNetwork) }.getOrNull() ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
    }

    fun changeSoftwareDecoder(on: Boolean) {
        softwareDecoder = on
        StreamPrefs.setSoftwareDecoder(prefs, on)
        reconnect()
    }

    fun changeLightStream(on: Boolean) {
        if (on == lightStream) return
        lightStream = on
        StreamPrefs.setLightStream(prefs, on)
        reconnect()
    }

    /**
     * Refaz a conexao com as opcoes novas. A pausa deixa a sessao antiga soltar
     * a surface e a camera antes de a nova pedir as duas.
     */
    private fun reconnect() {
        if (!connected) return
        toggleConnection()
        main.postDelayed(reconnectTask, RECONNECT_DELAY_MS)
    }

    fun toggleConnection() {
        main.removeCallbacks(reconnectTask)
        warning = ""
        problem = null
        hasSound = false
        main.removeCallbacks(offerSideSound)
        sideSoundOffered = false
        if (connected) {
            cancelRepeat()
            move.close()
            moving = null
            stopTalk()
            session?.disconnect()
            session = null
            connected = false
            streaming = false
            recording = false
        } else {
            val addr = NetAddress.parse(host)
            if (addr == null) {
                status = res.getString(R.string.status_invalid_address)
                return
            }
            // Endereco/senha persistidos em qualquer caminho de conexao (#64):
            // no proximo boot o app reconecta sozinho (TV boxes).
            prefs.edit().putString("host", host).putString("pass", password).apply()
            YooLog.add("INFO", "SES", "endereco salvo nos prefs: ${safeHost()}")
            val pass = addr.password ?: password.trim()
            val stream = StreamPath.choose(addr, lightStream)
            YooLog.add(
                "INFO", "SES",
                "conectando ${addr.host}:${addr.port} path=${stream.path} user=${addr.username}" +
                    " modo_ptz=$ptzMode"
            )
            // O status chega da thread do RTSP: publicar em Compose de la
            // desalinha o snapshot. Sempre pela main.
            val gen = ++sessionGen
            val s = CameraSession(
                getApplication(), addr.host, addr.port, pass,
                username = addr.username, path = stream.path, ptzMode = ptzMode,
                softwareDecoder = softwareDecoder, fallbackPath = stream.fallback,
            ) { msg ->
                main.post { if (gen == sessionGen) status = msg }
            }
            s.onPtzBusy = { cmd ->
                main.post { if (gen == sessionGen && connected) moving = cmd?.let(::invertPtz) }
            }
            s.onWarning = { msg -> main.post { if (gen == sessionGen) warning = msg } }
            s.onVideoSize = { w, h ->
                main.post {
                    if (gen == sessionGen) {
                        videoSize = w to h
                        clampOffset()
                    }
                }
            }
            s.onFirstFrame = {
                main.post {
                    if (gen != sessionGen) return@post
                    streaming = true
                    problem = null
                    // Da tempo de a propria transmissao Leve mandar som.
                    if (stream.fallback != null && !canHear) {
                        main.removeCallbacks(offerSideSound)
                        main.postDelayed(offerSideSound, SIDE_SOUND_WAIT_MS)
                    }
                }
            }
            s.onSideAudioFailed = {
                main.post {
                    if (gen != sessionGen) return@post
                    lightSound = false
                    session?.setSideAudio(false)
                    toast(R.string.light_sound_failed)
                }
            }
            s.onProblem = { p -> main.post { if (gen == sessionGen) problem = describe(p) } }
            s.onSound = {
                main.post {
                    if (gen != sessionGen) return@post
                    hasSound = true
                    // O Leve tem som proprio: a segunda conexao sobra.
                    if (sideSoundOffered) {
                        sideSoundOffered = false
                        session?.setSideAudio(false)
                        session?.setAudioEnabled(audioOn)
                    }
                }
            }
            s.onLost = {
                main.post {
                    if (gen != sessionGen) return@post
                    streaming = false
                    noteDrop()
                }
            }
            s.onEnded = {
                main.post {
                    if (gen != sessionGen) return@post
                    // Sessao acabou (desistiu ou desconectou): encerra decoder e
                    // audio desta sessao e volta o botao para "conectar".
                    cancelRepeat()
                    move.close()
                    moving = null
                    stopTalk()
                    session?.disconnect()
                    session = null
                    connected = false
                    streaming = false
                    recording = false
                    main.removeCallbacks(offerSideSound)
                    sideSoundOffered = false
                }
            }
            s.setRetryAllowed(foreground)
            session = s
            // O Surface do TextureView normalmente ja existe antes de conectar.
            s.setSurface(currentSurface)
            s.setAudioEnabled(audioOn)
            s.connect()
            connected = true
        }
    }

    /**
     * O app saiu da tela: segura as reconexoes em vez de bater na camera de 2
     * em 2 segundos. O stream que ja esta de pe continua.
     */
    fun setAppForeground(value: Boolean) {
        foreground = value
        // Fora da tela o microfone nunca fica ligado.
        if (!value) stopTalk()
        session?.setRetryAllowed(value)
        main.removeCallbacks(backgroundStop)
        if (!simpleScreen) return
        // A tela simples nao tem botao de desligar: para sozinha ao sair e
        // volta sozinha ao abrir. A espera cobre o giro e saidas rapidas.
        if (!value) main.postDelayed(backgroundStop, BACKGROUND_STOP_MS)
        else if (currentSurface != null) tryAutoConnect()
    }

    private val backgroundStop = Runnable {
        if (!foreground && connected && !recording) {
            YooLog.add("INFO", "SES", "app fora da tela; parando o video")
            toggleConnection()
        }
    }

    private fun noteDrop() {
        val now = System.currentTimeMillis()
        dropTimes.addLast(now)
        while (dropTimes.isNotEmpty() && now - dropTimes.first() > 10 * 60_000L) dropTimes.removeFirst()
        if (dropTimes.size >= 3 && !batteryHint) {
            batteryHint = true
            YooLog.add("WARN", "SES", "3 quedas em 10 min; sugerindo liberar da economia de bateria")
        }
    }

    fun toggleRecording() {
        val s = session ?: return
        recording = s.toggleRecording()
    }

    fun ptz(command: String) {
        session?.ptz(invertPtz(command))
    }

    /**
     * Botao PTZ pressionado (issue #29): o comando sai no toque e repete
     * enquanto o dedo fica no botao — movimento continuo, em vez de um
     * degrau solto no ACTION_UP. [ptzStop] manda a parada no gesto de soltar.
     */
    fun ptzStart(direction: String) {
        YooLog.add("INFO", "PTZ", "toque DOWN $direction")
        move.holdStarted()
        beginRepeat(invertPtz(direction), "STOP")
    }

    /** Botao PTZ solto: para a repeticao e manda o STOP guardado. */
    fun ptzStop(direction: String) {
        YooLog.add("INFO", "PTZ", "toque UP $direction")
        move.holdEnded()
        endRepeat(invertPtz(direction))
    }

    /**
     * Zoom da CAMERA (otico/digital do firmware) por botao segurado — antes os
     * botoes +/- so faziam zoom digital da tela e nada era enviado (issue #29).
     * [zoomIn] true = ZOOM_IN, false = ZOOM_OUT.
     */
    fun cameraZoomStart(zoomIn: Boolean) {
        val cmd = if (zoomIn) "ZOOM_IN" else "ZOOM_OUT"
        YooLog.add("INFO", "PTZ", "toque DOWN $cmd")
        beginRepeat(cmd, "ZOOM_STOP")
    }

    fun cameraZoomStop(zoomIn: Boolean) {
        val cmd = if (zoomIn) "ZOOM_IN" else "ZOOM_OUT"
        YooLog.add("INFO", "PTZ", "toque UP $cmd")
        endRepeat(cmd)
    }

    private fun invertPtz(command: String): String = if (ptzInvert) when (command) {
        "UP" -> "DOWN"
        "DOWN" -> "UP"
        "LEFT" -> "RIGHT"
        "RIGHT" -> "LEFT"
        else -> command
    } else command

    /** Comando em repeticao no momento (null = nenhum botao segurado). */
    private var repeatCommand: String? = null
    private var repeatStopCmd = "STOP"
    private var repeatRunnable: Runnable? = null
    private var repeatStartedAt = 0L

    private fun beginRepeat(cmd: String, stopCmd: String) {
        if (repeatCommand == cmd) return
        // Segundo botao apertado com o primeiro ainda preso: o primeiro ganha
        // um STOP e o novo assume (nao deixar dois comandos se alternando).
        endRepeat(sendStop = true)
        repeatStopCmd = stopCmd
        repeatCommand = cmd
        repeatStartedAt = System.currentTimeMillis()
        session?.ptz(cmd)
        val r = object : Runnable {
            override fun run() {
                if (repeatCommand == cmd) {
                    session?.ptz(cmd, repeat = true)
                    main.postDelayed(this, PTZ_REPEAT_MS)
                }
            }
        }
        repeatRunnable = r
        main.postDelayed(r, PTZ_REPEAT_MS)
    }

    private fun endRepeat(cmd: String? = null, sendStop: Boolean = true) {
        val active = repeatCommand ?: return
        if (cmd != null && cmd != active) return // soltou um botao que ja nao esta ativo
        repeatRunnable?.let { main.removeCallbacks(it) }
        repeatRunnable = null
        repeatCommand = null
        val dur = if (repeatStartedAt > 0) System.currentTimeMillis() - repeatStartedAt else 0L
        repeatStartedAt = 0L
        YooLog.add(
            "INFO", "PTZ",
            "fim $active (${dur}ms)" + if (sendStop) "; enviando $repeatStopCmd" else ""
        )
        if (sendStop) session?.ptz(repeatStopCmd)
    }

    /** Sessao acabou: cala a repeticao sem mandar STOP (nao ha pra quem enviar). */
    private fun cancelRepeat() = endRepeat(sendStop = false)

    fun toggleAudio() {
        if (!hasSound) {
            lightSound = !lightSound
            StreamPrefs.setLightSound(prefs, lightSound)
            session?.setSideAudio(lightSound)
            return
        }
        audioOn = !audioOn
        prefs.edit().putBoolean("audioOn", audioOn).apply()
        session?.setAudioEnabled(audioOn)
    }

    /** Zoom pelos botoes +/-: centrado no meio do quadro. */
    fun zoomBy(delta: Float) {
        if (viewW <= 0f || viewH <= 0f) {
            zoom = (zoom + delta).coerceIn(1f, MAX_ZOOM)
            return
        }
        applyGesture((zoom + delta) / zoom, 0f, 0f, viewW / 2f, viewH / 2f)
    }

    /**
     * Zoom por gesto (pinch): fator multiplicativo ancorado no ponto sob os
     * dedos (centroid), com arrasto (pan) junto, travado pra nao mostrar borda.
     */
    fun applyGesture(zoomChange: Float, panX: Float, panY: Float, cx: Float, cy: Float) {
        val w = viewW
        val h = viewH
        if (w <= 0f || h <= 0f) return
        val newZoom = (zoom * zoomChange).coerceIn(1f, MAX_ZOOM)
        val f = newZoom / zoom
        val dx = cx - w / 2f
        val dy = cy - h / 2f
        val nx = offsetX * f + dx * (1f - f) + panX
        val ny = offsetY * f + dy * (1f - f) + panY
        zoom = newZoom
        offsetX = nx
        offsetY = ny
        clampOffset()
    }

    /** Prende o arrasto a borda da imagem (nao da area preta em volta). */
    private fun clampOffset() {
        val (w, h) = VideoFit.shown(viewW, viewH, videoSize.first, videoSize.second, rotation)
        val maxX = ((zoom * w - viewW) / 2f).coerceAtLeast(0f)
        val maxY = ((zoom * h - viewH) / 2f).coerceAtLeast(0f)
        offsetX = offsetX.coerceIn(-maxX, maxX)
        offsetY = offsetY.coerceIn(-maxY, maxY)
    }

    /** Toque duplo: alterna entre 1x e 2x ancorado no ponto tocado. */
    fun onDoubleTap(x: Float, y: Float) {
        if (zoom > 1.01f) {
            resetView()
        } else {
            applyGesture(2f, 0f, 0f, x, y)
        }
    }

    fun resetView() {
        zoom = 1f
        offsetX = 0f
        offsetY = 0f
    }

    fun cycleRotation() {
        rotation = (rotation + 90) % 360
        offsetX = 0f
        offsetY = 0f
    }

    fun onSurfaceReady(): Boolean = connected

    /** Campos extras do relatorio de diagnostico v2 (tela, Doze, Wi-Fi, etc). */
    fun diagExtra(): Map<String, String> {
        val app = getApplication<Application>()
        val out = LinkedHashMap<String, String>()
        val pm = app.getSystemService(Context.POWER_SERVICE) as? PowerManager
        if (pm != null) {
            out[res.getString(R.string.report_screen)] = if (pm.isInteractive) "on" else "off"
            out[res.getString(R.string.report_doze)] =
                if (android.os.Build.VERSION.SDK_INT >= 23) pm.isDeviceIdleMode.toString() else "?"
            out[res.getString(R.string.report_battery_opt)] =
                if (android.os.Build.VERSION.SDK_INT >= 23)
                    (!pm.isIgnoringBatteryOptimizations(app.packageName)).toString() else "?"
        }
        val wifi = app.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        runCatching {
            @Suppress("DEPRECATION")
            val info = wifi?.connectionInfo ?: return@runCatching
            out[res.getString(R.string.report_wifi)] =
                "rssi=${info.rssi}dBm link=${info.linkSpeed}Mbps"
        }
        out[res.getString(R.string.report_ptz_mode)] = ptzMode
        return out
    }

    /** Varre a rede local atras de cameras RTSP. Resultado vai para foundHosts. */
    fun scanNetwork() {
        if (scanning) {
            scanner?.cancel()
            scanner = null
            scanning = false
            status = res.getString(R.string.status_scan_cancelled)
            return
        }
        foundHosts = emptyList()
        scanning = true
        status = res.getString(R.string.status_scanning)
        val s = LanScanner(
            onFound = { ip ->
                main.post {
                    foundHosts = foundHosts + ip
                    status = res.getString(R.string.status_camera_found, ip)
                }
            },
            onDone = {
                main.post {
                    scanning = false
                    scanner = null
                    if (foundHosts.isEmpty()) status = res.getString(R.string.status_no_camera) else
                        status = res.getString(R.string.status_pick_ip)
                }
            }
        )
        scanner = s
        s.start()
    }

    override fun onCleared() {
        scanner?.cancel()
        main.removeCallbacks(reconnectTask)
        main.removeCallbacks(backgroundStop)
        move.close()
        stopTalk()
        main.removeCallbacks(unmute)
        main.removeCallbacks(offerSideSound)
        cancelRepeat()
        session?.disconnect()
        session = null
        surfaceKeeper.release()
    }

    private companion object {
        const val MAX_ZOOM = 5f
        const val RECONNECT_DELAY_MS = 1_000L
        const val BACKGROUND_STOP_MS = 5_000L
        const val SIDE_SOUND_WAIT_MS = 3_000L
        const val TALK_ECHO_MS = 1_000L
        /** Sem uso por este tempo, as setas da tela simples somem. */
        const val MOVE_IDLE_MS = 15_000L
        /** Repeticao do comando enquanto o botao fica pressionado. */
        const val PTZ_REPEAT_MS = 400L
    }
}
