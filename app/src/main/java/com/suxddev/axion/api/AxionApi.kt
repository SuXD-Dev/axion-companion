package com.suxddev.axion.api

import com.suxddev.axion.data.GenPrefs
import com.suxddev.axion.data.Persona
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.sse.EventSource
import okhttp3.sse.EventSourceListener
import okhttp3.sse.EventSources
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

/**
 * Cliente do axiond — réplica fiel de axion-site/lib/api.ts:
 *  · mesmo origin do site (base URL configurável, ex.: http://192.168.1.234:3001);
 *  · auth em TODA chamada: Authorization: Bearer <token> do /api/login;
 *  · erros: {error: "..."} do corpo, senão "HTTP <code>";
 *  · SSE: POST + frames data:{json}\n\n (okhttp-sse faz o parse do protocolo).
 *
 * Token NUNCA é logado. O provider entrega o token do cofre sob demanda.
 */
class AxionApi(
    private val tokenProvider: () -> String,
    @Volatile var baseUrl: String,
) {
    private val json = "application/json; charset=utf-8".toMediaType()

    // Pool SEM IDLE: o axiond antigo (<0.10.5) respondia "Connection: keep-alive" e
    // fechava o socket logo depois — o okhttp guardava a conexão morta no pool e o
    // request seguinte (health, chat) estourava "unexpected end of stream".
    // Sem pool, cada request abre TCP fresco (handshake em LAN é sub-ms — de graça).
    // Com axiond ≥0.10.5 o header agora é "Connection: close" honesto; aqui fica a
    // cinta e o suspensor: funciona com daemon velho e novo.
    //
    // ⚠ maxIdleConnections = 0, mas keepAliveDuration PRECISA ser > 0: o OkHttp 5
    // tem require(keepAliveDuration > 0) no RealConnectionPool. Com 0ns ele lança
    // IllegalArgumentException NO CONSTRUTOR do AxionApi → AxionViewModel não é
    // criado → crash NA ABERTURA (v2.1.1, nunca mais: 1ns aqui é só para satisfazer
    // o require — com maxIdle=0 nenhuma conexão sobra viva pra ele importar).
    private val client = OkHttpClient.Builder()
        .connectionPool(ConnectionPool(0, 1, TimeUnit.NANOSECONDS))
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    // SSE não pode ter read timeout: o stream fica aberto por minutos.
    // retryOnConnectionFailure DESLIGADO de propósito: re-POSTar /api/chat em silêncio
    // geraria a resposta DUPLICADA. Reconexão é manual (erro na tela → usuário reenvia).
    private val sseClient = client.newBuilder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .retryOnConnectionFailure(false)
        .build()

    private fun normalize(url: String): String = url.trim().trimEnd('/')

    private fun request(path: String): Request.Builder {
        val b = Request.Builder().url(normalize(baseUrl) + path)
        val tok = tokenProvider()
        if (tok.isNotBlank()) b.header("Authorization", "Bearer $tok")
        return b
    }

    private suspend fun execute(req: Request): JSONObject = withContext(Dispatchers.IO) {
        client.newCall(req).execute().use { r ->
            val body = r.body?.string().orEmpty()
            val j = try {
                if (body.isBlank()) JSONObject() else JSONObject(body)
            } catch (e: Exception) {
                JSONObject()
            }
            if (!r.isSuccessful) {
                throw ApiException(j.optString("error").ifBlank { "HTTP ${r.code}" }, r.code)
            }
            j
        }
    }

    private suspend fun executeArray(req: Request): JSONArray = withContext(Dispatchers.IO) {
        client.newCall(req).execute().use { r ->
            val body = r.body?.string().orEmpty()
            if (!r.isSuccessful) {
                val msg = try {
                    JSONObject(body).optString("error")
                } catch (e: Exception) {
                    ""
                }
                throw ApiException(msg.ifBlank { "HTTP ${r.code}" }, r.code)
            }
            try {
                JSONArray(body)
            } catch (e: Exception) {
                JSONArray()
            }
        }
    }

    // ---- auth ----

    suspend fun login(user: String, pass: String): Pair<String, String> {
        val body = JSONObject().put("user", user).put("pass", pass).toString()
        val j = execute(
            Request.Builder()
                .url(normalize(baseUrl) + "/api/login")
                .header("Content-Type", "application/json")
                .post(body.toRequestBody(json))
                .build(),
        )
        val token = j.optString("token")
        if (token.isBlank()) throw ApiException(j.optString("error").ifBlank { "login sem token" })
        return token to j.optString("user", user)
    }

    /** Boot: valida o token salvo. {enabled, me:{name}} — igual ao site. */
    suspend fun me(): JSONObject = execute(request("/api/me").get().build())

    suspend fun logout() {
        try {
            execute(request("/api/logout").post("{}".toRequestBody(json)).build())
        } catch (e: Exception) {
            // revogar no servidor é best-effort; o token local é limpo sempre
        }
    }

    // ---- health ----

    suspend fun health(): Health = Health.from(execute(request("/api/health").get().build()))

    // ---- sessões ----

    suspend fun sessions(): List<SessionRow> {
        val arr = executeArray(request("/api/sessions").get().build())
        return buildList {
            for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { add(SessionRow.from(it)) }
        }
    }

    suspend fun session(id: String): Sess =
        Sess.from(execute(request("/api/session?id=$id").get().build()))

    suspend fun createSession(): Sess =
        Sess.from(execute(request("/api/session").post("{}".toRequestBody(json)).build()))

    suspend fun deleteSession(id: String) {
        execute(request("/api/session?id=$id").delete().build())
    }

    suspend fun stop(sessionId: String?) {
        val body = JSONObject().put("session_id", sessionId ?: "").toString()
        execute(request("/api/stop").post(body.toRequestBody(json)).build())
    }

    // ---- prefs (sync entre dispositivos — único caminho, igual ao site) ----

    suspend fun getPrefs(): JSONObject = execute(request("/api/prefs").get().build())

    suspend fun putPrefs(prefs: JSONObject): JSONObject =
        execute(request("/api/prefs").put(JSONObject().put("prefs", prefs).toString().toRequestBody(json)).build())

    // ---- provedores (v2.4) — mesmo painel do site ----
    suspend fun providers(): JSONObject = execute(request("/api/providers").get().build())

    suspend fun discoverModels(providerId: String): JSONObject {
        val body = JSONObject().put("providerId", providerId).toString()
        return execute(request("/api/providers/discover").post(body.toRequestBody(json)).build())
    }

    suspend fun setModel(providerId: String, modelId: String, add: Boolean = true): JSONObject {
        val body = JSONObject().put("providerId", providerId).put("modelId", modelId).put("add", add).toString()
        return execute(request("/api/providers/models").post(body.toRequestBody(json)).build())
    }

    // ---- wallpapers (v2.4) — mesma nuvem pessoal do site ----
    suspend fun wallpapers(): JSONArray = executeArray(request("/api/wallpapers").get().build())

    /** upload: bytes crus + nome no header (o axiond fareja PNG/JPEG/WEBP). */
    suspend fun uploadWallpaper(name: String, bytes: ByteArray) {
        withContext(Dispatchers.IO) {
            client.newCall(
                request("/api/wallpaper")
                    .header("Content-Type", "application/octet-stream")
                    .header("X-Filename", name)
                    .post(bytes.toRequestBody("application/octet-stream".toMediaType()))
                    .build(),
            ).execute().use { r ->
                if (!r.isSuccessful) {
                    val msg = try { JSONObject(r.body?.string().orEmpty()).optString("error") } catch (e: Exception) { "" }
                    throw ApiException(msg.ifBlank { "HTTP ${r.code}" }, r.code)
                }
            }
        }
    }

    /** bytes de um arquivo servido pelo axiond (ex.: /wallpapers/x.png) — com token na query. */
    suspend fun fetchBytes(path: String): ByteArray = withContext(Dispatchers.IO) {
        val tok = tokenProvider()
        val sep = if (path.contains('?')) '&' else '?'
        val req = Request.Builder()
            .url(normalize(baseUrl) + path + (if (tok.isNotBlank()) "${sep}key=$tok" else ""))
            .get()
            .build()
        client.newCall(req).execute().use { r ->
            if (!r.isSuccessful) throw ApiException("HTTP ${r.code}", r.code)
            r.body?.bytes() ?: ByteArray(0)
        }
    }

    suspend fun deleteWallpaper(id: String) {
        execute(request("/api/wallpaper?id=$id").delete().build())
    }

    /** paleta por visão a partir de um wallpaper JÁ na nuvem do axiond. */
    suspend fun wallpaperPalette(wallpaperId: String): PaletteResult {
        val body = JSONObject().put("wallpaper_id", wallpaperId).toString()
        return PaletteResult.from(
            execute(request("/api/vision/palette").post(body.toRequestBody(json)).build()),
        )
    }

    // ---- paleta por visão ----

    /** dataUrl no formato "data:image/jpeg;base64,..." (igual ao wallpaper do site). */
    suspend fun visionPalette(dataUrl: String): PaletteResult {
        val body = JSONObject().put("data_url", dataUrl).toString()
        return PaletteResult.from(
            execute(request("/api/vision/palette").post(body.toRequestBody(json)).build()),
        )
    }

    // ---- terminal (PTY real) — usado pelo toggle do daemon ----

    suspend fun termNew(cwd: String = ""): String {
        val body = JSONObject().put("cwd", cwd).toString()
        return execute(request("/api/term/new").post(body.toRequestBody(json)).build()).optString("id")
    }

    suspend fun termInput(id: String, data: String) {
        val body = JSONObject().put("id", id).put("data", data).toString()
        execute(request("/api/term/input").post(body.toRequestBody(json)).build())
    }

    // ---- SSE ----

    interface SseCallbacks {
        fun onEvent(type: String, data: JSONObject)
        fun onFailure(message: String)
        fun onClosed()
    }

    private fun openSse(req: Request, cb: SseCallbacks): EventSource {
        val listener = object : EventSourceListener() {
            override fun onEvent(eventSource: EventSource, id: String?, type: String?, data: String) {
                try {
                    val j = JSONObject(data)
                    cb.onEvent(j.optString("type", type ?: ""), j)
                } catch (e: Exception) {
                    // evento inválido: ignora (regra do site)
                }
            }

            override fun onClosed(eventSource: EventSource) = cb.onClosed()

            override fun onFailure(eventSource: EventSource, t: Throwable?, response: Response?) {
                val msg = when {
                    // cancelamento local (stop/logout): okhttp 4 manda "Canceled", okhttp 5 "canceled"
                    t is IOException && (t.message?.contains("cancel", ignoreCase = true) == true) -> return
                    response != null && !response.isSuccessful -> {
                        val body = try {
                            response.body?.string().orEmpty()
                        } catch (e: Exception) {
                            ""
                        }
                        val err = try {
                            JSONObject(body).optString("error")
                        } catch (e: Exception) {
                            ""
                        }
                        err.ifBlank { "HTTP ${response.code}" }
                    }
                    else -> t?.message ?: "conexão caiu"
                }
                // "unexpected end of stream" é técnico e assusta: traduz pro usuário
                val friendly = if (msg.contains("unexpected end of stream")) {
                    "a conexão com o axiond caiu no meio da resposta — toque pra reenviar"
                } else {
                    msg
                }
                cb.onFailure(friendly)
            }
        }
        return EventSources.createFactory(sseClient).newEventSource(req, listener)
    }

    /**
     * POST /api/chat — streaming token a token.
     * Modo Work vai como "code" (contrato do servidor). NoThinking força think:false.
     * `Connection: close` em TODO SSE: o axiond (C++, sem timeout de chunked) fecha
     * conexões keep-alive reaproveitadas no meio do stream → "unexpected end of
     * stream" no okhttp. Conexão fresca por stream elimina a raiz do problema.
     * (POST não é idempotente: caiu, o usuário reenvia — nunca re-POSTamos em silêncio.)
     */
    fun chat(
        sessionId: String,
        content: String,
        mode: String,
        gen: GenPrefs,
        persona: Persona,
        userName: String,
        cb: SseCallbacks,
    ): EventSource {
        val body = JSONObject()
            .put("session_id", sessionId)
            .put("content", content)
            .put("mode", mode)
            .put("temp", gen.temp.toDouble())
            .put("effort", gen.effort)
            .put("max_tokens", gen.maxTok)
            .put("auto", gen.auto)
            .put("model", gen.model)
            .put("web", gen.web)
            .put("think", if (gen.noThink) false else gen.think)
            .put(
                "persona",
                JSONObject()
                    .put("assistant", persona.axName.ifBlank { "Axion" })
                    .put("user", persona.youName.ifBlank { userName })
                    .put("instructions", persona.instructions),
            )
            .toString()
        val req = request("/api/chat")
            .header("Content-Type", "application/json")
            .header("Connection", "close")
            .post(body.toRequestBody(json))
            .build()
        return openSse(req, cb)
    }

    /**
     * POST /api/step (v2.1) — aprova/nega o RUN: pendente do modo code.
     * Resposta é SSE: eventos cmd (saída de cada comando) + o turno que segue.
     */
    fun step(
        sessionId: String,
        cmdId: String,
        approved: Boolean,
        gen: GenPrefs,
        persona: Persona,
        userName: String,
        cb: SseCallbacks,
    ): EventSource {
        val body = JSONObject()
            .put("session_id", sessionId)
            .put("cmd_id", cmdId)
            .put("approved", approved)
            .put("mode", "code")
            .put("temp", gen.temp.toDouble())
            .put("effort", gen.effort)
            .put("max_tokens", gen.maxTok)
            .put("auto", gen.auto)
            .put("model", gen.model)
            .put("web", gen.web)
            .put("think", if (gen.noThink) false else gen.think)
            .put(
                "persona",
                JSONObject()
                    .put("assistant", persona.axName.ifBlank { "Axion" })
                    .put("user", persona.youName.ifBlank { userName })
                    .put("instructions", persona.instructions),
            )
            .toString()
        val req = request("/api/step")
            .header("Content-Type", "application/json")
            .header("Connection", "close")
            .post(body.toRequestBody(json))
            .build()
        return openSse(req, cb)
    }

    /**
     * GET /api/term/stream?id=... — saída do PTY (daemon --run/--stop).
     * GET é idempotente: se a conexão cair SEM NENHUM evento (keep-alive morto
     * antes do primeiro frame), reabrimos 1 vez com o listener original. Se cair
     * de novo, aí sim vira erro pro usuário.
     */
    fun termStream(id: String, cb: SseCallbacks): EventSource {
        fun buildReq() = request("/api/term/stream?id=$id")
            .header("Connection", "close")
            .get()
            .build()
        return openSse(
            buildReq(),
            RetriableSse(cb) { openSse(buildReq(), cb) },
        )
    }
}

/**
 * Wrapper de callback que reabre um stream GET UMA vez quando a conexão cai
 * sem erro do servidor e sem nenhum evento ainda (keep-alive cortado pelo
 * daemon). O POST do chat NÃO usa isto: re-POSTar duplicaria a resposta.
 */
private class RetriableSse(
    private val inner: AxionApi.SseCallbacks,
    private val onRetry: () -> okhttp3.sse.EventSource,
) : AxionApi.SseCallbacks {
    private var retried = false
    private var sawEvent = false

    override fun onEvent(type: String, data: JSONObject) {
        sawEvent = true
        inner.onEvent(type, data)
    }

    override fun onFailure(message: String) {
        // HTTP 4xx/5xx = resposta REAL do servidor: não é queda de keep-alive, propaga
        if (!retried && !sawEvent && !message.contains("HTTP 4") && !message.contains("HTTP 5")) {
            retried = true
            onRetry()
        } else {
            inner.onFailure(message)
        }
    }

    override fun onClosed() = inner.onClosed()
}
