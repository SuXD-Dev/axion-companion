package com.suxddev.axion.api

import org.json.JSONArray
import org.json.JSONObject

/** Modelos do contrato real do axiond (verificado no fonte C++ e em axion-site/lib). */

data class Health(
    val ok: Boolean,
    val version: String,
    val model: String,
    val engine: String,
    val threads: Int,
    val ctx: Int,
    val busy: Boolean,
    val memories: Boolean,
    val auth: Boolean,
    val providers: Long,
    val os: String,
) {
    companion object {
        fun from(j: JSONObject) = Health(
            ok = j.optBoolean("ok"),
            version = j.optString("version"),
            model = j.optString("model"),
            engine = j.optString("engine"),
            threads = j.optInt("threads"),
            ctx = j.optInt("ctx"),
            busy = j.optBoolean("busy"),
            memories = j.optBoolean("memories"),
            auth = j.optBoolean("auth"),
            providers = j.optLong("providers"),
            os = j.optString("os"),
        )
    }
}

data class SessionRow(val id: String, val title: String, val mode: String) {
    companion object {
        fun from(j: JSONObject) = SessionRow(
            id = j.optString("id"),
            title = j.optString("title").ifBlank { "conversa" },
            mode = j.optString("mode", "chat"),
        )
    }
}

data class Source(val title: String, val url: String, val snippet: String)
data class Usage(val prompt: Int, val generated: Int, val ms: Long)

/** v2.1 — bloco de comando executado (evento "cmd" do axiond: RUN: do modo code) */
data class CmdBlock(
    val cmd: String,
    val out: String,
    val err: String,
    val code: Int?,
    val blocked: Boolean,
    val why: String,
) {
    companion object {
        fun from(j: JSONObject) = CmdBlock(
            cmd = j.optString("cmd"),
            out = j.optString("out"),
            err = j.optString("err"),
            code = if (j.isNull("code") || !j.has("code")) null else j.optInt("code"),
            blocked = j.optBoolean("blocked", false),
            why = j.optString("why"),
        )
    }
}

/** v2.1 — aprovação pendente de comando (o axiond espera o ✓/✗ do usuário) */
data class PendingApproval(
    val id: String,
    val commands: List<String>,
)

data class ChatMsg(
    val role: String,
    val content: String,
    val reasoning: String = "",
    val done: Boolean = false,
    val sources: List<Source> = emptyList(),
    val usage: Usage? = null,
    val model: String = "",
    /** v2.1 — comandos RUN: executados nesta resposta (modo code) */
    val cmds: List<CmdBlock> = emptyList(),
    /** v2.1 — a resposta foi retomada automaticamente (⤾) após queda de stream */
    val resumed: Boolean = false,
) {
    companion object {
        fun from(j: JSONObject): ChatMsg {
            val role = j.optString("role")
            val raw = j.optString("content")
            return ChatMsg(
                role = role,
                // assistant: passa pela guarda de papel (daemon velho pode ter
                // gravado "user: ..." ou bloco de harness dentro da resposta)
                content = if (role == "assistant") raw.sanitizeAssistant() else raw,
                done = true,
            )
        }
    }
}

data class Sess(
    val id: String,
    val cwd: String,
    val mode: String,
    val messages: List<ChatMsg>,
) {
    companion object {
        fun from(j: JSONObject): Sess {
            val arr = j.optJSONArray("messages") ?: JSONArray()
            val msgs = buildList {
                for (i in 0 until arr.length()) {
                    val m = arr.optJSONObject(i) ?: continue
                    val msg = ChatMsg.from(m)
                    // mensagens do HARNESS não viram bolha: são injeções do sistema,
                    // não fala do usuário (o axiond grava SEM o ']' no prefixo —
                    // "…TERMINAL — rodou em …" — este filtro nunca pode ter o ']').
                    // v1.0.2 do axiond também marca com harness:true — os dois caminhos
                    // valem (daemon novo e velho).
                    if (msg.role == "user" && (m.optBoolean("harness", false) || msg.content.isHarnessMessage())) continue
                    add(msg)
                }
            }
            return Sess(
                id = j.optString("id"),
                cwd = j.optString("cwd", "~"),
                mode = j.optString("mode", "chat"),
                messages = msgs,
            )
        }
    }
}

/** true para mensagens de papel user que o axiond injeta de máquina (não são fala do usuário). */
fun String.isHarnessMessage(): Boolean =
    startsWith("[SAÍDA DO TERMINAL") ||
        startsWith("[SKILL CARREGADO") ||
        startsWith("[RESUMO DA CONVERSA") ||
        startsWith("[RESULTADO DA BUSCA WEB")

/**
 * Guarda de papel no app (defesa em profundidade): remove rótulos de papel e
 * blocos de harness que um daemon antigo possa ter deixado no texto do
 * ASSISTENTE. O axiond v1.0.2 já faz isto no servidor; aqui garantimos a tela.
 */
fun String.sanitizeAssistant(): String {
    var t = this
    val label = Regex("^[ \\t]*(user|usu[aá]rio|usu[aá]ria|human|assistant|assistente|system|sistema)[ \\t]*:[ \\t]*", RegexOption.IGNORE_CASE)
    t = t.replace(label, "")
    for (tag in listOf("<terminal-output>", "</terminal-output>", "<skill_content>", "</skill_content>", "<summary>", "</summary>", "<mcp_servers>", "</mcp_servers>")) {
        t = t.replace(tag, "")
    }
    return t.trim()
}

data class PaletteResult(val nome: String, val cores: List<String>, val model: String) {
    companion object {
        fun from(j: JSONObject): PaletteResult {
            val arr = j.optJSONArray("cores") ?: JSONArray()
            val cores = buildList {
                for (i in 0 until arr.length()) add(arr.optString(i))
            }
            return PaletteResult(
                nome = j.optString("nome", "Paleta IA"),
                cores = cores,
                model = j.optString("model"),
            )
        }
    }
}

class ApiException(message: String, val httpCode: Int = 0) : Exception(message)
