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
import com.suxddev.axion.theme.EraPreset
import com.suxddev.axion.theme.MonetMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** Preferências de geração — mesmos campos/limites do ax_gen do site. */
data class GenPrefs(
    val temp: Float = 0.7f,
    val maxTok: Int = 1024,
    val auto: Boolean = false,
    val model: String = "auto",
    val web: Boolean = true,
    val think: Boolean = false,
    val noThink: Boolean = false,
)

/** AxionAI: identidade do assistente (ax_persona do site). */
data class Persona(
    val axName: String = "",
    val youName: String = "",
    val instructions: String = "",
)

data class AppSettings(
    val baseUrl: String = "http://192.168.1.234:3001",
    val era: EraPreset = EraPreset.EXPRESSIVE_2,
    val monet: MonetMode = MonetMode.OFF,
    /** null = segue o default da era (vidro padrão em miuix/expressive-2) */
    val glassOverride: Boolean? = null,
    val axionCores: List<String> = AXION_CORES_FIXAS,
    val userName: String = "",
    val cloudTs: Long = 0,
    val gen: GenPrefs = GenPrefs(),
    val persona: Persona = Persona(),
) {
    val glass: Boolean get() = glassOverride ?: eraSpecGlassDefault(era)

    private fun eraSpecGlassDefault(era: EraPreset): Boolean = when (era) {
        EraPreset.MIUIX, EraPreset.EXPRESSIVE_2 -> true
        else -> false
    }
}

private val Context.dataStore by preferencesDataStore(name = "axion_settings")

/**
 * Config local do app (DataStore). O sync entre dispositivos NÃO mora aqui:
 * quem sincroniza é o CloudSync via GET/PUT /api/prefs — nunca um segundo caminho.
 */
class SettingsStore(private val context: Context) {

    private object K {
        val BASE_URL = stringPreferencesKey("base_url")
        val ERA = stringPreferencesKey("era")
        val MONET = stringPreferencesKey("monet")
        val GLASS = stringPreferencesKey("glass") // "true" | "false" | "" (default da era)
        val CORES = stringPreferencesKey("axion_cores") // CSV de 6 hex
        val USER = stringPreferencesKey("user_name")
        val CLOUD_TS = longPreferencesKey("cloud_ts")
        val TEMP = floatPreferencesKey("gen_temp")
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
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { p -> p.toSettings() }

    suspend fun current(): AppSettings = settings.first()

    private fun Preferences.toSettings() = AppSettings(
        baseUrl = this[K.BASE_URL] ?: "http://192.168.1.234:3001",
        era = EraPreset.fromId(this[K.ERA]),
        monet = MonetMode.fromId(this[K.MONET]),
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
    )

    suspend fun setBaseUrl(url: String) = edit { it[K.BASE_URL] = url.trim().trimEnd('/') }
    suspend fun setEra(era: EraPreset) = edit { it[K.ERA] = era.id }
    suspend fun setMonet(mode: MonetMode) = edit { it[K.MONET] = mode.id }
    suspend fun setGlassOverride(value: Boolean?) = edit { it[K.GLASS] = value?.toString() ?: "" }
    suspend fun setAxionCores(cores: List<String>) = edit { it[K.CORES] = cores.joinToString(",") }
    suspend fun setUserName(name: String) = edit { it[K.USER] = name }
    suspend fun setCloudTs(ts: Long) = edit { it[K.CLOUD_TS] = ts }
    suspend fun setGen(gen: GenPrefs) = edit {
        it[K.TEMP] = gen.temp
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

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.dataStore.edit { block(it) }
    }

    /** Último health conhecido (cache para o widget Glance ler sem abrir o app). */
    suspend fun setLastHealth(json: String) = edit { it[K.LAST_HEALTH] = json }

    suspend fun lastHealth(): String? = context.dataStore.data.first()[K.LAST_HEALTH]
}
