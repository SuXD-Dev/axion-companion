package com.suxddev.axion.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.suxddev.axion.theme.AXION_CORES_FIXAS
import com.suxddev.axion.theme.LiveBlurConfig
import com.suxddev.axion.theme.Skin
import com.suxddev.axion.theme.MonetMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

/** Preferências de geração — mesmos campos/limites do ax_gen do site. */
data class GenPrefs(
    val temp: Float = 0.7f,
    val maxTok: Int = 1024,
    val auto: Boolean = false,
    val model: String = "auto",
    val web: Boolean = true,
    val think: Boolean = false,
    val noThink: Boolean = false,
    /** v2.3 — nível de raciocínio unificado; o daemon traduz por provedor */
    val effort: String = "medium",
)

/** AxionAI: identidade do assistente (ax_persona do site). */
data class Persona(
    val axName: String = "",
    val youName: String = "",
    val instructions: String = "",
)

/**
 * FERRAMENTAS (v2.1) — MCPs / Skills / Plugins do app. Têm nome + descrição +
 * toggle; o bloco das ATIVAS entra no prompt de cada mensagem (o axiond usa o
 * que souber: o protocolo RUN: do modo code é a mão do agente).
 */
data class ToolEntry(
    val id: String,
    val name: String,
    val desc: String,
    val enabled: Boolean,
    val builtin: Boolean = true,
)

data class ToolsState(
    val mcps: List<ToolEntry> = DEFAULT_MCPS,
    val skills: List<ToolEntry> = DEFAULT_SKILLS,
    val plugins: List<ToolEntry> = DEFAULT_PLUGINS,
) {
    fun active(): List<ToolEntry> = (mcps + skills + plugins).filter { it.enabled }

    companion object {
        val DEFAULT_MCPS = listOf(
            ToolEntry("axion-fs", "axion-fs", "arquivos e pastas do ~/Axion (ler, escrever, listar)", true),
            ToolEntry("axion-web", "axion-web", "busca web com leitura de página e citação de fontes", true),
            ToolEntry("axion-memory", "axion-memory", "memórias de longo prazo entre conversas (SQLite FTS5)", true),
        )
        val DEFAULT_SKILLS = listOf(
            ToolEntry("web-dev", "web-dev", "sites e apps completos de uma vez", false),
            ToolEntry("pptx", "pptx", "apresentações .pptx prontas", false),
            ToolEntry("xlsx", "xlsx", "planilhas, relatórios e dashboards .xlsx", false),
            ToolEntry("image-gen", "image-gen", "imagens por descrição", false),
        )
        val DEFAULT_PLUGINS = listOf(
            ToolEntry("axion-code", "axion-code", "CLI de programação universal (AxionCode)", true),
            ToolEntry("term", "term", "terminal bash real via PTY no aparelho", true),
        )
    }
}

/** Serialização das tools: JSON de uma linha (DataStore gosta de string). */
object ToolsJson {
    fun encode(t: ToolsState): String {
        fun arr(list: List<ToolEntry>) = JSONArray().apply {
            list.forEach { e ->
                put(JSONObject().put("id", e.id).put("name", e.name).put("desc", e.desc).put("enabled", e.enabled))
            }
        }
        return JSONObject()
            .put("mcps", arr(t.mcps))
            .put("skills", arr(t.skills))
            .put("plugins", arr(t.plugins))
            .toString()
    }

    fun decode(raw: String?): ToolsState {
        if (raw.isNullOrBlank()) return ToolsState()
        return try {
            val j = JSONObject(raw)
            fun list(key: String): List<ToolEntry> {
                val a = j.optJSONArray(key) ?: return emptyList()
                return buildList {
                    for (i in 0 until a.length()) {
                        val e = a.optJSONObject(i) ?: continue
                        add(
                            ToolEntry(
                                id = e.optString("id"),
                                name = e.optString("name").ifBlank { e.optString("id") },
                                desc = e.optString("desc"),
                                enabled = e.optBoolean("enabled", false),
                            ),
                        )
                    }
                }
            }
            ToolsState(mcps = list("mcps"), skills = list("skills"), plugins = list("plugins"))
        } catch (e: Exception) {
            ToolsState()
        }
    }
}

data class GlassConfig(
    val blurDp: Int = 24,
    val saturation: Float = 1.5f,
    val tintAlpha: Float = 0.40f,
    val rimAlpha: Float = 0.10f,
)

data class AppSettings(
    val baseUrl: String = "http://192.168.1.234:3001",
    val skin: Skin = Skin.AXION,
    val monet: MonetMode = MonetMode.OFF,
    /** null = segue o default da era (vidro padrão em miuix/expressive-2) */
    val glassOverride: Boolean? = null,
    val axionCores: List<String> = AXION_CORES_FIXAS,
    val userName: String = "",
    val cloudTs: Long = 0,
    val gen: GenPrefs = GenPrefs(),
    val persona: Persona = Persona(),
    /** v2.2 — Blur de profundidade OneUI (só quando há overlay por cima do chat) */
    val liveBlur: LiveBlurConfig = LiveBlurConfig.DEFAULT,
    /** v2.1 — design do Modo Code (codex / claude-code / claude-desktop / qwen-*) */
    val codeDesign: String = "codex",
    /** v2.1 — MCPs/Skills/Plugins ativos (vai pro prompt de cada turno) */
    val tools: ToolsState = ToolsState(),
    /** v2.4 — Liquid Glass configurável: desfoque, saturação, tint e brilho da borda */
    val glassCfg: GlassConfig = GlassConfig(),
) {
    val glass: Boolean get() = glassOverride ?: skinGlassDefault(skin)

    /** vidro por padrão só na skin Axion (orbes + chrome de vidro); apps reais são chapados */
    private fun skinGlassDefault(skin: Skin): Boolean = skin == Skin.AXION
}

private val Context.dataStore by preferencesDataStore(name = "axion_settings")

/**
 * Config local do app (DataStore). O sync entre dispositivos NÃO mora aqui:
 * quem sincroniza é o CloudSync via GET/PUT /api/prefs — nunca um segundo caminho.
 */
class SettingsStore(private val context: Context) {

    private object K {
        val BASE_URL = stringPreferencesKey("base_url")
        val SKIN = stringPreferencesKey("skin")
        val MONET = stringPreferencesKey("monet")
        val GLASS = stringPreferencesKey("glass") // "true" | "false" | "" (default da era)
        val GLASS_BLUR = intPreferencesKey("glass_blur")
        val GLASS_SAT = floatPreferencesKey("glass_sat")
        val GLASS_TINT = floatPreferencesKey("glass_tint")
        val GLASS_RIM = floatPreferencesKey("glass_rim")
        val CORES = stringPreferencesKey("axion_cores") // CSV de 6 hex
        val USER = stringPreferencesKey("user_name")
        val CLOUD_TS = longPreferencesKey("cloud_ts")
        val TEMP = floatPreferencesKey("gen_temp")
        val EFFORT = stringPreferencesKey("gen_effort")
        val MAXTOK = intPreferencesKey("gen_max_tok")
        val AUTO = booleanPreferencesKey("gen_auto")
        val MODEL = stringPreferencesKey("gen_model")
        val WEB = booleanPreferencesKey("gen_web")
        val THINK = booleanPreferencesKey("gen_think")
        val NOTHINK = booleanPreferencesKey("gen_nothink")
        val P_AX = stringPreferencesKey("persona_ax")
        val P_YOU = stringPreferencesKey("persona_you")
        val P_INS = stringPreferencesKey("persona_instructions")
        val LAST_HEALTH = stringPreferencesKey("last_health")
        // v2.2 — Blur de profundidade (só enabled/intensity) · Code Design · Tools (LOCAIS)
        val LB_EN = booleanPreferencesKey("lb_enabled")
        val LB_INT = floatPreferencesKey("lb_intensity")
        val CODE_DESIGN = stringPreferencesKey("code_design")
        val TOOLS = stringPreferencesKey("tools_json")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { p -> p.toSettings() }

    suspend fun current(): AppSettings = settings.first()

    private fun Preferences.toSettings() = AppSettings(
        baseUrl = this[K.BASE_URL] ?: "http://192.168.1.234:3001",
        skin = Skin.fromId(this[K.SKIN]),
        monet = MonetMode.fromId(this[K.MONET]),
        glassCfg = GlassConfig(
            blurDp = (this[K.GLASS_BLUR] ?: 24).coerceIn(0, 48),
            saturation = (this[K.GLASS_SAT] ?: 1.5f).coerceIn(0.5f, 2.5f),
            tintAlpha = (this[K.GLASS_TINT] ?: 0.40f).coerceIn(0f, 0.9f),
            rimAlpha = (this[K.GLASS_RIM] ?: 0.10f).coerceIn(0f, 0.6f),
        ),
        glassOverride = when (this[K.GLASS]) {
            "true" -> true
            "false" -> false
            else -> null
        },
        axionCores = this[K.CORES]?.split(",")?.filter { it.isNotBlank() }
            ?.takeIf { it.size == 6 } ?: AXION_CORES_FIXAS,
        userName = this[K.USER] ?: "",
        cloudTs = this[K.CLOUD_TS] ?: 0L,
        gen = GenPrefs(
            temp = (this[K.TEMP] ?: 0.7f).coerceIn(0f, 1.2f),
            effort = (this[K.EFFORT] ?: "medium").let { if (it == "low" || it == "high") it else "medium" },
            maxTok = (this[K.MAXTOK] ?: 1024).coerceIn(128, 2048) / 64 * 64,
            auto = this[K.AUTO] ?: false,
            model = (this[K.MODEL] ?: "auto").ifBlank { "auto" },
            web = this[K.WEB] ?: true,
            think = this[K.THINK] ?: false,
            noThink = this[K.NOTHINK] ?: false,
        ),
        persona = Persona(
            axName = (this[K.P_AX] ?: "").take(24),
            youName = (this[K.P_YOU] ?: "").take(24),
            instructions = (this[K.P_INS] ?: "").take(2000),
        ),
        liveBlur = LiveBlurConfig(
            enabled = this[K.LB_EN] ?: true,
            intensity = (this[K.LB_INT] ?: 0.65f).coerceIn(0f, 1f),
        ),
        codeDesign = (this[K.CODE_DESIGN] ?: "codex").ifBlank { "codex" },
        tools = ToolsJson.decode(this[K.TOOLS]),
    )

    suspend fun setBaseUrl(url: String) = edit { it[K.BASE_URL] = url.trim().trimEnd('/') }
    suspend fun setSkin(skin: Skin) = edit { it[K.SKIN] = skin.id }
    suspend fun setMonet(mode: MonetMode) = edit { it[K.MONET] = mode.id }
    suspend fun setGlassOverride(value: Boolean?) = edit { it[K.GLASS] = value?.toString() ?: "" }

    suspend fun setGlassConfig(cfg: GlassConfig) = edit {
        it[K.GLASS_BLUR] = cfg.blurDp
        it[K.GLASS_SAT] = cfg.saturation
        it[K.GLASS_TINT] = cfg.tintAlpha
        it[K.GLASS_RIM] = cfg.rimAlpha
    }
    suspend fun setAxionCores(cores: List<String>) = edit { it[K.CORES] = cores.joinToString(",") }
    suspend fun setUserName(name: String) = edit { it[K.USER] = name }
    suspend fun setCloudTs(ts: Long) = edit { it[K.CLOUD_TS] = ts }
    suspend fun setGen(gen: GenPrefs) = edit {
        it[K.TEMP] = gen.temp
        it[K.EFFORT] = gen.effort
        it[K.MAXTOK] = gen.maxTok
        it[K.AUTO] = gen.auto
        it[K.MODEL] = gen.model
        it[K.WEB] = gen.web
        it[K.THINK] = gen.think
        it[K.NOTHINK] = gen.noThink
    }
    suspend fun setPersona(p: Persona) = edit {
        it[K.P_AX] = p.axName.take(24)
        it[K.P_YOU] = p.youName.take(24)
        it[K.P_INS] = p.instructions.take(2000)
    }

    /** v2.2 — Blur de profundidade / Code Design / Tools (só aqui: blob do site NÃO muda) */
    suspend fun setLiveBlur(cfg: LiveBlurConfig) = edit {
        it[K.LB_EN] = cfg.enabled
        it[K.LB_INT] = cfg.intensity
    }

    suspend fun setCodeDesign(id: String) = edit { it[K.CODE_DESIGN] = id }

    suspend fun setTools(t: ToolsState) = edit { it[K.TOOLS] = ToolsJson.encode(t) }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.dataStore.edit { block(it) }
    }

    /** Último health conhecido (cache para o widget Glance ler sem abrir o app). */
    suspend fun setLastHealth(json: String) = edit { it[K.LAST_HEALTH] = json }

    suspend fun lastHealth(): String? = context.dataStore.data.first()[K.LAST_HEALTH]
}
