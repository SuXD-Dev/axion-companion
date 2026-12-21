package com.suxddev.axion.vm

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.suxddev.axion.api.ApiException
import com.suxddev.axion.api.AxionApi
import com.suxddev.axion.api.ChatMsg
import com.suxddev.axion.api.CmdBlock
import com.suxddev.axion.api.Health
import com.suxddev.axion.api.PendingApproval
import com.suxddev.axion.api.Sess
import com.suxddev.axion.api.SessionRow
import com.suxddev.axion.api.Source
import com.suxddev.axion.api.Usage
import com.suxddev.axion.data.AppSettings
import com.suxddev.axion.data.CloudSync
import com.suxddev.axion.data.GenPrefs
import com.suxddev.axion.data.Persona
import com.suxddev.axion.data.SettingsStore
import com.suxddev.axion.data.TokenVault
import com.suxddev.axion.data.ToolEntry
import com.suxddev.axion.data.ToolsState
import com.suxddev.axion.daemon.DaemonController
import com.suxddev.axion.terminal.AnsiStreamParser
import com.suxddev.axion.terminal.LocalShell
import com.suxddev.axion.theme.LiveBlurConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import okhttp3.sse.EventSource
import org.json.JSONObject

/** checking = validando token salvo · open = tela de login · ok = dentro (igual ao site) */
enum class Auth { CHECKING, OPEN, OK }

class AxionViewModel(app : Application) : AndroidViewModel(app) {

    val store = SettingsStore(app)
    val api = AxionApi(
        tokenProvider = { TokenVault.load(getApplication()) },
        baseUrl = "http://192.168.1.234:3001",
    )
    private val cloud = CloudSync(api, store)

    var settings by mutableStateOf(AppSettings())
        private set

    var auth by mutableStateOf(Auth.CHECKING)
        private set
    var health by mutableStateOf<Health?>(null)
        private set
    var healthOnline by mutableStateOf<Boolean?>(null) // null = ainda não sei
        private set

    val sessions = mutableStateListOf<SessionRow>()
    var sid by mutableStateOf<String?>(null)
        private set
    var cwd by mutableStateOf("~")
        private set
    var mode by mutableStateOf("chat") // "chat" | "code" (chip Work) | "lol"
        private set

    val msgs = mutableStateListOf<ChatMsg>()
    var streaming by mutableStateOf(false)
        private set
    var input by mutableStateOf("")

    var toast by mutableStateOf<String?>(null)
        private set
    var errBubble by mutableStateOf<String?>(null)
        private set

    /** v2.1 — status do turno em texto (buscando…, fallback…, codex pensando…) */
    var streamNote by mutableStateOf<String?>(null)
        private set

    /** v2.1 — comando RUN: pendente de aprovação (modo code) */
    var pendingApproval by mutableStateOf<PendingApproval?>(null)
        private set

    var loginBusy by mutableStateOf(false)
        private set
    var loginError by mutableStateOf<String?>(null)
        private set

    val daemonLog = mutableStateListOf<String>()
    var daemonBusy by mutableStateOf(false)
        private set

    var paletteBusy by mutableStateOf(false)
        private set

    // ---- terminal (v2.1) ----
    val termLines = mutableStateListOf<AnsiStreamParser.TLine>()
    var termRemote by mutableStateOf(true)
    var termActive by mutableStateOf(false)
        private set
    private var termId: String? = null
    private var termSrc: EventSource? = null
    private var termShell: LocalShell? = null
    private var termFeeder = AnsiStreamParser.Feeder()

    private var chatStream: EventSource? = null
    private var manualStop = false // stop/logout: a queda do SSE é esperada, não é erro
    private var healthJob: Job? = null
    private var sawDelta = false   // v2.1: já chegou texto neste turno (→ resume automático)
    private var resumeAttempts = 0 // 1 retomada silenciosa por turno (POST não é idempotente)
    private val daemon = DaemonController(
        api = api,
        scope = viewModelScope,
        onLog = { line -> viewModelScope.launch(Dispatchers.Main) {
            // janela deslizante: log do PTY não cresce sem limite (stream longo = jank)
            if (daemonLog.size >= 400) daemonLog.removeAt(0)
            daemonLog.add(line)
        } },
        onStateChange = { busy -> viewModelScope.launch(Dispatchers.Main) { daemonBusy = busy } },
        onFinished = { viewModelScope.launch(Dispatchers.Main) { refreshHealthOnce() } },
    )

    init {
        viewModelScope.launch {
            settings = store.settings.first()
            api.baseUrl = settings.baseUrl
            // acompanha mudanças de config (inclusive as vindas do sync)
            launch {
                store.settings.collect {
                    settings = it
                    api.baseUrl = it.baseUrl
                }
            }
            boot()
        }
    }

    // ---- boot / auth ----

    private suspend fun boot() {
        val token = TokenVault.load(getApplication())
        if (token.isBlank()) {
            auth = Auth.OPEN
            return
        }
        try {
            val j = api.me()
            if (!j.optBoolean("enabled", true)) {
                TokenVault.clear(getApplication())
                auth = Auth.OPEN
                return
            }
            auth = Auth.OK
            cloud.pull()
            startHealth()
            loadSessions()
        } catch (e: Exception) {
            if (e is ApiException && e.httpCode == 401) {
                TokenVault.clear(getApplication())
                auth = Auth.OPEN
            } else {
                // offline com token salvo: entra mesmo assim e mostra estado offline
                auth = Auth.OK
                healthOnline = false
                startHealth()
            }
        }
    }

    fun login(baseUrl: String, user: String, pass: String) {
        if (loginBusy) return
        loginBusy = true
        loginError = null
        viewModelScope.launch {
            try {
                val u = normalizeUrl(baseUrl)
                store.setBaseUrl(u)
                api.baseUrl = u
                val (token, name) = api.login(user.trim(), pass)
                TokenVault.save(getApplication(), token)
                store.setUserName(name)
                auth = Auth.OK
                cloud.pull()
                startHealth()
                loadSessions()
                showToast("bem-vindo, $name 🔓")
            } catch (e: Exception) {
                loginError = e.message ?: "falha no login"
            } finally {
                loginBusy = false
            }
        }
    }

    fun logout() {
        // cancela ANTES de limpar estado: nenhum callback pode escrever após o logout
        chatStream?.cancel()
        chatStream = null
        streaming = false
        daemon.cancel()
        termStop()
        viewModelScope.launch {
            api.logout()
            TokenVault.clear(getApplication())
            auth = Auth.OPEN
            sessions.clear()
            msgs.clear()
            sid = null
            health = null
            healthOnline = null
            healthJob?.cancel()
            showToast("sessão encerrada")
        }
    }

    // ---- health ----

    private fun startHealth() {
        healthJob?.cancel()
        healthJob = viewModelScope.launch {
            while (true) {
                refreshHealthOnce()
                delay(12_000) // mesmo intervalo do site
            }
        }
    }

    private var healthFetching = false

    fun refreshHealthOnce() {
        if (healthFetching) return // timeout (30s) > intervalo (12s): sem sobreposição
        healthFetching = true
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val h = api.health()
                // cache pro widget Glance (sem token no JSON, só status)
                val j = JSONObject()
                    .put("version", h.version)
                    .put("model", h.model)
                    .put("threads", h.threads)
                    .put("os", h.os)
                    .put("busy", h.busy)
                    .put("ts", System.currentTimeMillis())
                store.setLastHealth(j.toString())
                main {
                    health = h
                    healthOnline = true
                }
            } catch (e: Exception) {
                main {
                    health = null
                    healthOnline = false
                }
            } finally {
                healthFetching = false
            }
        }
    }

    // ---- sessões ----

    fun loadSessions() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val list = api.sessions()
                main {
                    sessions.clear()
                    sessions.addAll(list)
                }
            } catch (e: Exception) {
                // offline: mantém o que tem
            }
        }
    }

    fun openSession(id: String) {
        if (streaming) return showToast("espere a resposta terminar")
        viewModelScope.launch {
            try {
                val s: Sess = api.session(id)
                sid = s.id
                cwd = s.cwd
                mode = s.mode.ifBlank { "chat" }
                msgs.clear()
                msgs.addAll(s.messages)
                pendingApproval = null
            } catch (e: Exception) {
                showToast(e.message ?: "erro ao abrir sessão")
            }
        }
    }

    fun newChat() {
        viewModelScope.launch {
            try {
                val s = api.createSession()
                sid = s.id
                cwd = s.cwd
                msgs.clear()
                pendingApproval = null
                loadSessions()
            } catch (e: Exception) {
                showToast(e.message ?: "erro ao criar conversa")
            }
        }
    }

    fun delSession(id: String) {
        viewModelScope.launch {
            try {
                api.deleteSession(id)
            } catch (e: Exception) {
                // some da lista mesmo assim se era a atual
            }
            if (id == sid) {
                sid = null
                msgs.clear()
            }
            loadSessions()
        }
    }

    fun selectMode(m: String) {
        mode = m
    }

    // ---- chat SSE ----

    private fun main(block: () -> Unit) {
        viewModelScope.launch(Dispatchers.Main) { block() }
    }

    /** acrescenta texto na última resposta (ou abre uma nova) — regra do useAxionChat */
    private fun appendToLast(field: String, text: String) {
        val last = msgs.lastOrNull()
        if (last != null && last.role == "assistant" && (field == "reasoning" || !last.done)) {
            val i = msgs.lastIndex
            msgs[i] = when (field) {
                "reasoning" -> last.copy(reasoning = last.reasoning + text)
                else -> last.copy(content = last.content + text)
            }
        } else {
            msgs.add(
                ChatMsg(
                    role = "assistant",
                    content = if (field == "content") text else "",
                    reasoning = if (field == "reasoning") text else "",
                ),
            )
        }
    }

    /** AxionAI: apaga N caracteres do fim da última resposta (a IA "rabisca" e corrige) */
    private fun eraseFromLast(n: Int) {
        val last = msgs.lastOrNull() ?: return
        if (last.role != "assistant" || last.content.isEmpty()) return
        msgs[msgs.lastIndex] = last.copy(content = last.content.dropLast(n.coerceAtMost(last.content.length)))
    }

    private fun tagLast(patch: (ChatMsg) -> ChatMsg) {
        val last = msgs.lastOrNull()
        if (last != null && last.role == "assistant") msgs[msgs.lastIndex] = patch(last)
        else msgs.add(patch(ChatMsg(role = "assistant", content = "")))
    }

    private fun handleEv(type: String, e: JSONObject) {
        when (type) {
            "delta" -> appendToLast("content", e.optString("text"))
            "erase" -> eraseFromLast(e.optInt("n"))
            "reasoning" -> appendToLast("reasoning", e.optString("text"))
            "stats" -> tagLast { it.copy(done = true) }
            "sources" -> {
                val arr = e.optJSONArray("results")
                val sources = buildList {
                    if (arr != null) for (i in 0 until arr.length()) {
                        val r = arr.optJSONObject(i) ?: continue
                        val url = r.optString("url")
                        if (url.startsWith("http://") || url.startsWith("https://")) {
                            add(Source(r.optString("title").ifBlank { url }, url, r.optString("snippet")))
                        }
                    }
                }
                tagLast { it.copy(sources = sources) }
            }
            "usage" -> tagLast {
                it.copy(usage = Usage(e.optInt("prompt"), e.optInt("generated"), e.optLong("ms")))
            }
            "model" -> tagLast { it.copy(model = e.optString("model")) }
            "reset" -> tagLast { it.copy(content = "", reasoning = "") }
            // v2.1 — modo code de verdade: comandos RUN: executados entram na resposta
            "cmd" -> tagLast { it.copy(cmds = it.cmds + CmdBlock.from(e)) }
            // v2.1 — o axiond espera o ✓/✗ do usuário antes de rodar o comando
            "approval" -> {
                val cmds = buildList {
                    val arr = e.optJSONArray("commands")
                    if (arr != null) for (i in 0 until arr.length()) add(arr.optString(i))
                }
                pendingApproval = PendingApproval(e.optString("id"), cmds)
            }
            "denied" -> {
                pendingApproval = null
                showToast("comando negado")
            }
            // v2.1 — pipeline visível: busca, fallback, memórias
            "search" -> streamNote = if (e.optString("state") == "buscando") "🔍 buscando: ${e.optString("q")}" else null
            "pipeline" -> streamNote = "⤳ ${e.optString("stage", "")} · ${e.optString("model", "")}"
            "error" -> {
                errBubble = "⚠ " + e.optString("message", "erro")
                showToast(e.optString("message", "erro"))
            }
            // memory: as memórias já entram invisíveis no system prompt — sem UI
        }
    }

    /** v2.1 — o turno usa as tools ATIVAS (MCPs/Skills/Plugins) como contexto */
    private fun personaWithTools(): Persona {
        val base = settings.persona
        val act: List<ToolEntry> = settings.tools.active()
        if (act.isEmpty()) return base
        val block = buildString {
            append("\n\n[FERRAMENTAS CONECTADAS NESTE TURNO]\n")
            act.forEach { append("· ").append(it.name).append(" — ").append(it.desc).append('\n') }
            append("Use as que fizerem sentido; para executar algo de verdade no aparelho use o protocolo RUN: (uma linha, só nos modos work/code), senão explique o que a ferramenta faria.")
        }
        return base.copy(instructions = (base.instructions + block).take(2000))
    }

    fun send(text: String? = null) {
        val content = (text ?: input).trim()
        if (content.isEmpty() || streaming) return
        viewModelScope.launch {
            try {
                if (sid == null) {
                    val s = api.createSession()
                    sid = s.id
                    cwd = s.cwd
                }
            } catch (e: Exception) {
                showToast(e.message ?: "sem conexão com o axiond")
                return@launch
            }
            if (text == null) input = ""
            msgs.add(ChatMsg(role = "user", content = content))
            pendingApproval = null
            resumeAttempts = 0
            startStream(content)
        }
    }

    private fun chatCb(): AxionApi.SseCallbacks = object : AxionApi.SseCallbacks {
        override fun onEvent(type: String, data: JSONObject) = main {
            if (type == "delta" || type == "reasoning") sawDelta = true
            handleEv(type, data)
        }

        override fun onFailure(message: String) = main { onStreamFailure(message) }

        override fun onClosed() = main { finishStream() }
    }

    private fun startStream(content: String) {
        errBubble = null
        manualStop = false
        sawDelta = false
        streaming = true
        val gen = settings.gen
        chatStream = api.chat(
            sessionId = sid!!,
            content = content,
            mode = mode,
            gen = gen,
            persona = personaWithTools(),
            userName = settings.userName,
            cb = chatCb(),
        )
    }

    /** v2.1 — queda de stream que NÃO é erro do servidor → RETOMADA automática:
     *  o texto que já chegou fica, um turno [SISTEMA] continua do ponto exato,
     *  e o usuário nem fica sabendo (badge ⤾ na bolha). */
    private fun onStreamFailure(msg: String) {
        if (manualStop) {
            // fomos NÓS que paramos (botão stop): queda esperada, sem erro na tela
            manualStop = false
            finishStream()
            return
        }
        val last = msgs.lastOrNull()
        val partial = last != null && last.role == "assistant" && last.content.isNotBlank()
        if (partial && sawDelta && resumeAttempts < 1 && isStreamDrop(msg)) {
            resumeAttempts++
            tagLast { it.copy(resumed = true) }
            errBubble = null
            streamNote = "⤾ retomando o stream…"
            startStream(RESUME_PROMPT)
            return
        }
        errBubble = "⚠ $msg"
        finishStream()
    }

    private fun finishStream() {
        streaming = false
        streamNote = null
        chatStream = null
        val last = msgs.lastOrNull()
        if (last != null && last.role == "assistant" && !last.done) {
            msgs[msgs.lastIndex] = last.copy(done = true)
        }
        loadSessions()
    }

    fun stopGen() {
        manualStop = true
        chatStream?.cancel()
        chatStream = null
        errBubble = null
        viewModelScope.launch(Dispatchers.IO) {
            try {
                api.stop(sid)
            } catch (e: Exception) {
                // já caiu
            }
        }
        finishStream()
    }

    // ---- aprovação de comando (modo code — o RUN: espera o ✓/✗) ----

    fun approveCmd(ok: Boolean) {
        val ap = pendingApproval ?: return
        if (sid == null || streaming) return
        pendingApproval = null
        resumeAttempts = 0
        errBubble = null
        manualStop = false
        sawDelta = false
        streaming = true
        val gen = settings.gen
        chatStream = api.step(
            sessionId = sid!!,
            cmdId = ap.id,
            approved = ok,
            gen = gen,
            persona = personaWithTools(),
            userName = settings.userName,
            cb = chatCb(),
        )
    }

    // ---- terminal (v2.1) ----

    fun termStart(remote: Boolean) {
        if (termActive) return
        termRemote = remote
        termLines.clear()
        termFeeder = AnsiStreamParser.Feeder()
        if (remote) {
            viewModelScope.launch {
                try {
                    termId = api.termNew()
                    termActive = true
                    addTermText("▸ PTY do axiond — bash de verdade no aparelho\r\n")
                    termSrc = api.termStream(
                        termId!!,
                        object : AxionApi.SseCallbacks {
                            override fun onEvent(type: String, data: JSONObject) = main {
                                if (type == "out") addTermText(data.optString("text"))
                            }

                            override fun onFailure(message: String) = main {
                                termActive = false
                                addTermText("\r\n✗ stream do PTY caiu: $message\r\n")
                            }

                            override fun onClosed() = main {
                                if (termActive && termRemote) {
                                    termActive = false
                                    addTermText("\r\n✗ o PTY fechou (daemon reiniciou?)\r\n")
                                }
                            }
                        },
                    )
                } catch (e: Exception) {
                    showToast("PTY remoto falhou (${e.message ?: "?"}) — use o local")
                    termRemote = false
                }
            }
        } else {
            val shell = LocalShell { line -> main { addTermLine(line) } }
            termShell = shell
            viewModelScope.launch {
                termActive = shell.start()
                if (termActive) {
                    addTermText("▸ sh local (sandbox do app — offline de boa)\r\n")
                } else {
                    showToast("não consegui abrir o sh local")
                }
            }
        }
    }

    private fun addTermText(raw: String) {
        termFeeder.feed(raw).forEach(::addTermLine)
    }

    private fun addTermLine(line: AnsiStreamParser.TLine) {
        termLines.add(line)
        if (termLines.size > 600) termLines.removeAt(0) // janela deslizante
    }

    fun termSend(cmd: String) {
        if (cmd.isBlank()) return
        if (termRemote) {
            val id = termId ?: return
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    api.termInput(id, cmd + "\n")
                } catch (e: Exception) {
                    main { showToast("input do PTY falhou") }
                }
            }
        } else {
            viewModelScope.launch { termShell?.write(cmd + "\n") }
        }
    }

    fun termCtrlC() {
        if (termRemote) {
            val id = termId ?: return
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    api.termInput(id, "\u0003")
                } catch (e: Exception) {
                }
            }
        } else {
            viewModelScope.launch { termShell?.write("\u0003") }
        }
    }

    fun termClear() {
        termLines.clear()
    }

    fun termStop() {
        termSrc?.cancel()
        termSrc = null
        termShell?.stop()
        termShell = null
        termActive = false
    }

    // ---- daemon ----

    fun daemonToggle(run: Boolean) {
        if (daemonBusy) return
        daemonLog.clear()
        daemon.toggle(run)
    }

    // ---- paleta por visão ----

    /** v2.4 — paleta por visão de um wallpaper que JÁ está na nuvem do axiond. */
    fun applyWallpaperPaletteById(wallpaperId: String) {
        if (paletteBusy) return
        paletteBusy = true
        viewModelScope.launch {
            try {
                val pal = api.wallpaperPalette(wallpaperId)
                if (pal.cores.size >= 6) {
                    store.setAxionCores(pal.cores.take(6))
                    store.setMonet(com.suxddev.axion.theme.MonetMode.AXION)
                    cloud.push()
                    showToast("paleta \"${pal.nome}\" aplicada ✨")
                } else {
                    showToast("a visão devolveu menos de 6 cores")
                }
            } catch (e: Exception) {
                showToast(e.message ?: "falha na paleta por visão")
            } finally {
                paletteBusy = false
            }
        }
    }

    /** dataUrl "data:image/jpeg;base64,..." vindo do wallpaper escolhido no app. */
    fun applyWallpaperPalette(dataUrl: String) {
        if (paletteBusy) return
        paletteBusy = true
        viewModelScope.launch {
            try {
                val pal = api.visionPalette(dataUrl)
                if (pal.cores.size >= 6) {
                    store.setAxionCores(pal.cores.take(6))
                    store.setMonet(com.suxddev.axion.theme.MonetMode.AXION)
                    cloud.push()
                    showToast("paleta \"${pal.nome}\" aplicada ✨")
                } else {
                    showToast("a visão devolveu menos de 6 cores")
                }
            } catch (e: Exception) {
                showToast(e.message ?: "falha na paleta por visão")
            } finally {
                paletteBusy = false
            }
        }
    }

    // ---- prefs (mudanças locais → push no MESMO blob do site) ----

    fun setSkin(skin: com.suxddev.axion.theme.Skin) {
        viewModelScope.launch { store.setSkin(skin); cloud.push() }
    }

    fun setMonet(m: com.suxddev.axion.theme.MonetMode) {
        viewModelScope.launch { store.setMonet(m); cloud.push() }
    }

    fun setGlassOverride(v: Boolean?) {
        viewModelScope.launch { store.setGlassOverride(v); cloud.push() }
    }

    /** v2.1 — Live Blur / Code Design / Tools: LOCAIS (não vão pro blob do site) */
    fun setLiveBlur(cfg: LiveBlurConfig) {
        viewModelScope.launch { store.setLiveBlur(cfg) }
    }

    fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }

    fun setGlassConfig(cfg: com.suxddev.axion.data.GlassConfig) {
        viewModelScope.launch { store.setGlassConfig(cfg) }
    }

    fun setCodeDesign(id: String) {
        viewModelScope.launch { store.setCodeDesign(id) }
    }

    fun setTools(t: ToolsState) {
        viewModelScope.launch { store.setTools(t) }
    }

    fun setGen(gen: GenPrefs) {
        viewModelScope.launch { store.setGen(gen); cloud.push() }
    }

    fun setBaseUrl(url: String) {
        // api.baseUrl É AGORA, síncrono: o health que vem depois precisa bater no
        // endereço NOVO — a gravação no DataStore é async e o collector demora um frame
        val u = normalizeUrl(url)
        api.baseUrl = u
        viewModelScope.launch {
            store.setBaseUrl(u)
            refreshHealthOnce()
        }
    }

    /** Sem esquema → http:// (o app fala com o axiond na LAN do próprio usuário). */
    private fun normalizeUrl(raw: String): String {
        val u = raw.trim().trimEnd('/')
        return if (u.startsWith("http://") || u.startsWith("https://")) u else "http://$u"
    }

    /** Fecha a bolha de erro do composer (X). */
    fun dismissErr() {
        errBubble = null
    }

    fun setPersona(p: com.suxddev.axion.data.Persona) {
        viewModelScope.launch { store.setPersona(p); cloud.push() }
    }

    // ---- toast ----

    fun showToast(m: String) {
        toast = m
        viewModelScope.launch {
            delay(3400)
            if (toast == m) toast = null
        }
    }

    fun dismissToast() {
        toast = null
    }

    override fun onCleared() {
        chatStream?.cancel()
        healthJob?.cancel()
        daemon.cancel()
        termStop()
        super.onCleared()
    }

    companion object {
        /** Mensagem de retomada: o modelo continua EXATAMENTE de onde cortou. */
        private const val RESUME_PROMPT =
            "[SISTEMA] A conexão caiu no meio da sua resposta. Continue EXATAMENTE de onde parou: " +
                "não repita nada já escrito, não cumprimente de novo, apenas continue a resposta " +
                "do ponto exato em que cortou."

        /** Queda de transporte (não erro do servidor) → candidata a retomada. */
        private fun isStreamDrop(msg: String): Boolean {
            val m = msg.lowercase()
            val drop = listOf(
                "unexpected end of stream", "conexão caiu", "stream", "reset",
                "timeout", "timed out", "eof", "econn", "broken pipe", "falhou",
            ).any { m.contains(it) }
            val server = m.contains("http 4") || m.contains("http 5")
            return drop && !server
        }
    }
}
