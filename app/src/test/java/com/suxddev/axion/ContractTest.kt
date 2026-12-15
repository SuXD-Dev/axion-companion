package com.suxddev.axion

import androidx.compose.ui.graphics.toArgb
import com.suxddev.axion.api.ApiException
import com.suxddev.axion.api.Health
import com.suxddev.axion.api.PaletteResult
import com.suxddev.axion.api.SessionRow
import com.suxddev.axion.api.Sess
import com.suxddev.axion.data.AppSettings
import com.suxddev.axion.data.GenPrefs
import com.suxddev.axion.data.Persona
import com.suxddev.axion.theme.EraPreset
import com.suxddev.axion.theme.MonetMode
import com.suxddev.axion.theme.axionFixedPalette
import com.suxddev.axion.theme.paletteFromCores
import com.suxddev.axion.theme.parseHex
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Contrato do axiond verificado no fonte (CONTEXT.md §2) — o que roda no CI
 * junto do assembleDebug (testDebugUnitTest). Tudo puro-JVM: sem device,
 * sem Android SDK, sem rede.
 */
class ContractTest {

    // ---- /api/health ----

    @Test
    fun healthCompleto() {
        val j = JSONObject()
            .put("ok", true).put("version", "1.0").put("model", "axion-2b.gguf")
            .put("engine", "llama.cpp").put("threads", 4).put("ctx", 4096)
            .put("busy", false).put("memories", true).put("auth", true)
            .put("providers", 2L).put("os", "Linux")
        val h = Health.from(j)
        assertTrue(h.ok)
        assertEquals("1.0", h.version)
        assertEquals("axion-2b.gguf", h.model)
        assertEquals("llama.cpp", h.engine)
        assertEquals(4, h.threads)
        assertEquals(4096, h.ctx)
        assertFalse(h.busy)
        assertTrue(h.memories)
        assertTrue(h.auth)
        assertEquals(2L, h.providers)
        assertEquals("Linux", h.os)
    }

    @Test
    fun healthVazioNaoExplode() {
        val h = Health.from(JSONObject())
        assertFalse(h.ok)
        assertEquals("", h.model)
        assertEquals(0, h.threads)
    }

    // ---- /api/sessions + /api/session ----

    @Test
    fun sessionRowTituloFallback() {
        assertEquals("conversa", SessionRow.from(JSONObject().put("id", "a")).title)
        val r = SessionRow.from(JSONObject().put("id", "a").put("title", "t").put("mode", "code"))
        assertEquals("t", r.title)
        assertEquals("code", r.mode)
    }

    @Test
    fun sessFiltraSaidaDoTerminal() {
        // axiond.cpp (linha ~1137): o conteúdo começa com "[SAÍDA DO TERMINAL]\n"
        val arr = JSONArray()
            .put(JSONObject().put("role", "user").put("content", "[SAÍDA DO TERMINAL]\nfoo"))
            .put(JSONObject().put("role", "assistant").put("content", "ok"))
        val s = Sess.from(
            JSONObject().put("id", "x").put("mode", "chat").put("cwd", "/tmp").put("messages", arr),
        )
        assertEquals("x", s.id)
        assertEquals("/tmp", s.cwd)
        assertEquals("chat", s.mode)
        // saída de PTY não vira bolha — mesma regra do site
        assertEquals(1, s.messages.size)
        assertEquals("assistant", s.messages[0].role)
        assertEquals("ok", s.messages[0].content)
    }

    @Test
    fun sessDefaults() {
        val s = Sess.from(JSONObject())
        assertEquals("~", s.cwd)
        assertEquals("chat", s.mode)
        assertTrue(s.messages.isEmpty())
    }

    // ---- /api/vision/palette ----

    @Test
    fun paletteResultParse() {
        val j = JSONObject()
            .put("nome", "Noite Azul")
            .put("model", "axion-vision")
            .put(
                "cores",
                JSONArray()
                    .put("#0a0d14").put("#060810").put("#4da3ff")
                    .put("#b48fff").put("#eaf1ff").put("#8fa3cf"),
            )
        val p = PaletteResult.from(j)
        assertEquals("Noite Azul", p.nome)
        assertEquals("axion-vision", p.model)
        assertEquals(6, p.cores.size)
        assertEquals("#4da3ff", p.cores[2])
    }

    @Test
    fun paletteResultSemCores() {
        assertTrue(PaletteResult.from(JSONObject().put("nome", "x")).cores.isEmpty())
    }

    // ---- paletas (mesma matemática do site) ----

    @Test
    fun parseHexValido() {
        assertEquals(0xFF4DA3FF.toInt(), parseHex("#4da3ff")?.toArgb() ?: 0)
        assertEquals(0xFF0A0D14.toInt(), parseHex("0a0d14")?.toArgb() ?: 0)
    }

    @Test
    fun parseHexInvalidoNuncaLanca() {
        assertNull(parseHex("zzz123")) // hex inválido
        assertNull(parseHex("#12345")) // 5 dígitos
        assertNull(parseHex("#1234567")) // 7 dígitos
        assertNull(parseHex(""))
        assertNull(parseHex("#12 456")) // espaço no meio
    }

    @Test
    fun paletaFixaSempreValida() {
        val p = axionFixedPalette()
        assertEquals(0xFF0A0D14.toInt(), p.dark.background.toArgb())
        assertEquals(0xFF4DA3FF.toInt(), p.dark.primary.toArgb())
    }

    @Test
    fun paletaPorCoresFallbackDoSite() {
        // menos de 4 hex válidos → null (mesma regra do paletteFromAI)
        assertNull(paletteFromCores(listOf("#0a0d14", "#060810", "#4da3ff")))
        // 4 válidos → texto/fundo caem no fallback fixo, destaque vem do servidor
        val p = paletteFromCores(listOf("#0a0d14", "#060810", "#4da3ff", "#b48fff", "x", "y"))
        assertEquals(0xFF4DA3FF.toInt(), p?.dark?.primary?.toArgb() ?: 0)
        assertEquals(0xFFEAF1FF.toInt(), p?.dark?.onSurface?.toArgb() ?: 0)
    }

    // ---- enums e settings ----

    @Test
    fun eraPresetDesconhecidoCaiNoExpressive2() {
        assertEquals(EraPreset.EXPRESSIVE_2, EraPreset.fromId("não-existe"))
        assertEquals(EraPreset.MIUIX, EraPreset.fromId("miuix"))
        assertEquals(EraPreset.MATERIAL_2, EraPreset.fromId("material-2"))
    }

    @Test
    fun monetDesconhecidoCaiNoOff() {
        assertEquals(MonetMode.OFF, MonetMode.fromId("???"))
        assertEquals(MonetMode.AXION, MonetMode.fromId("axion"))
        assertEquals(MonetMode.SYSTEM, MonetMode.fromId("system"))
    }

    @Test
    fun glassDefaultDaEraEOverride() {
        // null = padrão da era: vidro só em miuix/expressive-2
        assertTrue(AppSettings(glassOverride = null, era = EraPreset.EXPRESSIVE_2).glass)
        assertTrue(AppSettings(glassOverride = null, era = EraPreset.MIUIX).glass)
        assertFalse(AppSettings(glassOverride = null, era = EraPreset.MATERIAL_2).glass)
        // override do usuário ganha sempre
        assertTrue(AppSettings(glassOverride = true, era = EraPreset.MATERIAL_2).glass)
        assertFalse(AppSettings(glassOverride = false, era = EraPreset.EXPRESSIVE_2).glass)
    }

    // ---- erros ----

    @Test
    fun apiExceptionCarregaOCodigo() {
        val e = ApiException("HTTP 500", 500)
        assertEquals(500, e.httpCode)
        assertEquals("HTTP 500", e.message)
    }

    // ---- gen/persona: clamps de segurança (SettingsStore aplica) ----

    @Test
    fun genPrefsSaoImutaveisECopyaveis() {
        val g = GenPrefs(temp = 0.7f, maxTok = 1024)
        val g2 = g.copy(noThink = true)
        assertFalse(g.noThink)
        assertTrue(g2.noThink)
        assertEquals(0.7f, g2.temp, 1e-6f)
        val p = Persona(axName = "ax", youName = "you", instructions = "i")
        assertEquals("ax", p.axName)
    }
}
