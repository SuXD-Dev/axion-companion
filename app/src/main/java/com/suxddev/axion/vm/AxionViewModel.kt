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
import com.suxddev.axion.api.Health
import com.suxddev.axion.api.Sess
import com.suxddev.axion.api.SessionRow
import com.suxddev.axion.api.Source
import com.suxddev.axion.api.Usage
import com.suxddev.axion.data.AppSettings
import com.suxddev.axion.data.CloudSync
import com.suxddev.axion.data.GenPrefs
import com.suxddev.axion.data.SettingsStore
import com.suxddev.axion.data.TokenVault
import com.suxddev.axion.daemon.DaemonController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import okhttp3.sse.EventSource
import org.json.JSONObject

/** checking = validando token salvo · open = tela de login · ok = dentro (igual ao site) */
enum class Auth { CHECKING, OPEN, OK }

class AxionViewModel(app: Application) : AndroidViewModel(app) {

    val store = SettingsStore(app)
    private val api = AxionApi(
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

    var loginBusy by mutableStateOf(false)
        private set
    var loginError by mutableStateOf<String?>(null)
        private set

    val daemonLog = mutableStateListOf<String>()
    var daemonBusy by mutableStateOf(false)
        private set

    var paletteBusy by mutableStateOf(false)
        private set

    private var chatStream: EventSource? = null
    private var manualStop = false // stop/logout: a queda do SSE é esperada, não é erro
    private var healthJob: Job? = null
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
            "error" -> {
                errBubble = "⚠ " + e.optString("message", "erro")
                showToast(e.optString("message", "erro"))
            }
            // cmd/approval/search/memory/pipeline: o app V1 é chat puro — os eventos de
            // terminal interativo ficam para uma próxima versão (ver docs/CONTEXT.md)
        }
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
            errBubble = null
            manualStop = false
            streaming = true
            val gen = settings.gen
            chatStream = api.chat(
                sessionId = sid!!,
                content = content,
                mode = mode,
                gen = gen,
                persona = settings.persona,
                userName = settings.userName,
                cb = object : AxionApi.SseCallbacks {
                    override fun onEvent(type: String, data: JSONObject) = main { handleEv(type, data) }

                    override fun onFailure(message: String) = main {
                        if (manualStop) {
                            // fomos NÓS que paramos (botão stop): queda esperada, sem erro na tela
                            manualStop = false
                        } else {
                            errBubble = "⚠ $message"
                        }
                        finishStream()
                    }

                    override fun onClosed() = main { finishStream() }
                },
            )
        }
    }

    private fun finishStream() {
        streaming = false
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

    // ---- daemon ----

    fun daemonToggle(run: Boolean) {
        if (daemonBusy) return
        daemonLog.clear()
        daemon.toggle(run)
    }

    // ---- paleta por visão ----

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
        super.onCleared()
    }
}
