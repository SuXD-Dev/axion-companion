package com.suxddev.axion.data

import com.suxddev.axion.api.AxionApi
import com.suxddev.axion.theme.EraPreset
import com.suxddev.axion.theme.MonetMode
import org.json.JSONObject

/**
 * Sync de prefs entre dispositivos — MESMO blob do site (lib/sync/cloud.ts):
 *   GET /api/prefs        → { user, prefs }
 *   PUT /api/prefs {prefs}→ { ok: true }        (teto de 512 KB no servidor)
 *
 * O envelope é { v: 1, updatedAt, ...chaves }. O site guarda as chaves dele
 * (theme, themeCss, cursor, wallpaper, glassAdv, palettes...) e o app guarda as
 * dele em "app" — o PUT faz MERGE com o blob atual do servidor para NUNCA
 * apagar as prefs do site. Um caminho só, como manda a regra.
 *
 * Silencioso por design: offline, 401 ou servidor velho = não sincroniza e pronto.
 */
class CloudSync(
    private val api: AxionApi,
    private val store: SettingsStore,
) {

    /** snapshot local das prefs do app (dentro da chave "app" do blob) */
    private fun appBlob(s: AppSettings): JSONObject = JSONObject()
        .put("baseUrl", s.baseUrl)
        .put("era", s.era.id)
        .put("monet", s.monet.id)
        .put("glass", s.glassOverride?.toString() ?: "")
        .put("cores", s.axionCores.joinToString(","))
        .put(
            "gen",
            JSONObject()
                .put("temp", s.gen.temp.toDouble())
                .put("maxTok", s.gen.maxTok)
                .put("auto", s.gen.auto)
                .put("model", s.gen.model)
                .put("web", s.gen.web)
                .put("think", s.gen.think)
                .put("noThink", s.gen.noThink),
        )
        .put(
            "persona",
            JSONObject()
                .put("axName", s.persona.axName)
                .put("youName", s.persona.youName)
                .put("instructions", s.persona.instructions),
        )

    /** PUT com merge: lê o blob atual, troca só o envelope + a chave "app". */
    suspend fun push() {
        val s = store.current()
        try {
            val current = api.getPrefs().optJSONObject("prefs") ?: JSONObject()
            val merged = JSONObject(current.toString()) // deep copy via round-trip
            merged.put("v", 1)
            merged.put("updatedAt", System.currentTimeMillis())
            merged.put("app", appBlob(s))
            // o gen do app também alimenta o ax_gen do site? NÃO: o site tem o dele.
            // Compartilhamos só persona/gen no namespace do app para não brigar com o site.
            api.putPrefs(merged)
            store.setCloudTs(merged.getLong("updatedAt"))
        } catch (e: Exception) {
            // offline / sem auth / servidor velho: modo local segue
        }
    }

    /**
     * Puxa o blob da conta. Só aplica se updatedAt for MAIS NOVO que o último visto
     * (nunca reverte um edit local recém-feito — mesma regra do ax_cloud_ts do site).
     */
    suspend fun pull() {
        val s = store.current()
        try {
            val prefs = api.getPrefs().optJSONObject("prefs") ?: return
            val ts = prefs.optLong("updatedAt", 0L)
            if (ts <= s.cloudTs) return
            val app = prefs.optJSONObject("app")
            if (app != null) {
                EraPreset.fromId(app.optString("era")).let { store.setEra(it) }
                MonetMode.fromId(app.optString("monet")).let { store.setMonet(it) }
                when (app.optString("glass")) {
                    "true" -> store.setGlassOverride(true)
                    "false" -> store.setGlassOverride(false)
                    else -> store.setGlassOverride(null)
                }
                val cores = app.optString("cores").split(",").filter { it.isNotBlank() }
                if (cores.size == 6) store.setAxionCores(cores)
                app.optJSONObject("gen")?.let { g ->
                    store.setGen(
                        GenPrefs(
                            temp = g.optDouble("temp", 0.7).toFloat().coerceIn(0f, 1.2f),
                            maxTok = g.optInt("maxTok", 1024).coerceIn(128, 2048) / 64 * 64,
                            auto = g.optBoolean("auto"),
                            model = g.optString("model", "auto").ifBlank { "auto" },
                            web = g.optBoolean("web", true),
                            think = g.optBoolean("think"),
                            noThink = g.optBoolean("noThink"),
                        ),
                    )
                }
                app.optJSONObject("persona")?.let { p ->
                    store.setPersona(
                        Persona(
                            axName = p.optString("axName").take(24),
                            youName = p.optString("youName").take(24),
                            instructions = p.optString("instructions").take(2000),
                        ),
                    )
                }
            }
            store.setCloudTs(ts)
        } catch (e: Exception) {
            // silencioso: sem sync, app funciona local
        }
    }
}
