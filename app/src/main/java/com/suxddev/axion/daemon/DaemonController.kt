package com.suxddev.axion.daemon

import com.suxddev.axion.api.AxionApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import okhttp3.sse.EventSource
import org.json.JSONObject

/**
 * Toggle do axiond via terminal real (PTY) do próprio servidor:
 *   POST /api/term/new → GET /api/term/stream?id= → POST /api/term/input
 *   com `cd ~/Axion && bash COLD.sh --run` (ou --stop).
 *
 * Detalhe inevitável: --stop derruba o PRÓPRIO servidor que segura o stream.
 * A queda da conexão depois de um stop é o resultado esperado, não erro.
 */
class DaemonController(
    private val api: AxionApi,
    private val scope: CoroutineScope,
    private val onLog: (String) -> Unit,
    private val onStateChange: (busy: Boolean) -> Unit,
    private val onFinished: () -> Unit,
) {
    private var stream: EventSource? = null
    private val ansi = Regex("\u001b\\[[0-9;?]*[A-Za-z]")

    fun toggle(run: Boolean) {
        onStateChange(true)
        onLog(if (run) "▶ subindo o axiond (COLD.sh --run)…" else "■ parando o axiond (COLD.sh --stop)…")
        scope.launch(Dispatchers.IO) {
            try {
                val id = api.termNew()
                if (id.isBlank()) {
                    onLog("⚠ o servidor não devolveu um PTY")
                    finish()
                    return@launch
                }
                stream = api.termStream(
                    id,
                    object : AxionApi.SseCallbacks {
                        override fun onEvent(type: String, data: JSONObject) {
                            when (type) {
                                "out" -> {
                                    val text = data.optString("text").replace(ansi, "").trimEnd()
                                    if (text.isNotBlank()) onLog(text)
                                }
                                "hello" -> {
                                    // PTY preso: agora sim manda o comando
                                    scope.launch(Dispatchers.IO) {
                                        try {
                                            api.termInput(id, "cd ~/Axion && bash COLD.sh ${if (run) "--run" else "--stop"}\n")
                                            if (!run) {
                                                onLog("comando enviado — o stream cai quando o daemon morre (esperado)")
                                            }
                                        } catch (e: Exception) {
                                            onLog("⚠ ${e.message}")
                                            finish()
                                        }
                                    }
                                }
                            }
                        }

                        override fun onFailure(message: String) {
                            onLog(if (run) "⚠ $message" else "stream encerrado ($message)")
                            finish()
                        }

                        override fun onClosed() {
                            onLog("stream do terminal encerrado")
                            finish()
                        }
                    },
                )
            } catch (e: Exception) {
                onLog("⚠ ${e.message ?: "falha ao abrir o terminal"}")
                finish()
            }
        }
    }

    private fun finish() {
        stream?.cancel()
        stream = null
        onStateChange(false)
        onFinished()
    }

    /** cancela o stream PTY (logout/fechamento do app) sem disparar novo health */
    fun cancel() {
        stream?.cancel()
        stream = null
        onStateChange(false)
    }
}
