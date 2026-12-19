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
import com.suxddev.axion.theme.MonetMode
import com.suxddev.axion.theme.Skin
import com.suxddev.axion.theme.SkinBrandGradient
import com.suxddev.axion.theme.axionFixedPalette
import com.suxddev.axion.theme.paletteFromCores
import com.suxddev.axion.theme.parseHex
import com.suxddev.axion.theme.skinSpec
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Contrato do axiond verificado no fonte (docs/CONTEXT.md §2) — o que roda no CI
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
    fun skinDesconhecidaCaiNoAxion() {
        assertEquals(Skin.AXION, Skin.fromId("não-existe"))
        // ids de ERA antigos migram silenciosamente pro Axion (não crasha prefs velhas)
        assertEquals(Skin.AXION, Skin.fromId("expressive-2"))
        assertEquals(Skin.AXION, Skin.fromId("miuix"))
        assertEquals(Skin.OPEN, Skin.fromId("open"))
        assertEquals(Skin.CRAIL, Skin.fromId("crail"))
        assertEquals(Skin.SPARK, Skin.fromId("spark"))
    }

    @Test
    fun monetDesconhecidoCaiNoOff() {
        assertEquals(MonetMode.OFF, MonetMode.fromId("???"))
        assertEquals(MonetMode.AXION, MonetMode.fromId("axion"))
        assertEquals(MonetMode.SYSTEM, MonetMode.fromId("system"))
    }

    @Test
    fun glassDefaultDaSkinEOverride() {
        // null = padrão da skin: vidro só na Axion (apps reais são chapados)
        assertTrue(AppSettings(glassOverride = null, skin = Skin.AXION).glass)
        assertFalse(AppSettings(glassOverride = null, skin = Skin.OPEN).glass)
        assertFalse(AppSettings(glassOverride = null, skin = Skin.CRAIL).glass)
        assertFalse(AppSettings(glassOverride = null, skin = Skin.SPARK).glass)
        // override do usuário ganha sempre
        assertTrue(AppSettings(glassOverride = true, skin = Skin.OPEN).glass)
        assertFalse(AppSettings(glassOverride = false, skin = Skin.AXION).glass)
    }

    // ---- skins (v2.0): cada skin é um design completo ----

    @Test
    fun skinsAssinaturaVisualCorreta() {
        // Open: grafite 212121 + enviar branco MONO
        val open = skinSpec(Skin.OPEN)
        assertEquals(0xFF212121.toInt(), open.dark.background.toArgb())
        assertEquals(0xFF10A37F.toInt(), open.dark.primary.toArgb())
        assertEquals(com.suxddev.axion.theme.SendStyle.MONO, open.traits.sendStyle)

        // Crail: marfim F0EEE6 no light + terracota D97757 + serif
        val crail = skinSpec(Skin.CRAIL)
        assertEquals(0xFFF0EEE6.toInt(), crail.light.background.toArgb())
        assertEquals(0xFFD97757.toInt(), crail.dark.primary.toArgb())
        assertTrue(crail.traits.assistantPlain)

        // Spark: 131314 + gradiente azul→roxo→rosa
        val spark = skinSpec(Skin.SPARK)
        assertEquals(0xFF131314.toInt(), spark.dark.background.toArgb())
        assertEquals(3, spark.traits.brandGradient.size)

        // Axion: COLD original — orbes, vidro, dark-first
        val axion = skinSpec(Skin.AXION)
        assertTrue(axion.traits.orbs)
        assertTrue(axion.traits.glassDefault)
        assertFalse(axion.traits.followsSystemDark)
    }

    @Test
    fun bolhaNeutraNasSkinsReais() {
        // apps reais: bolha do usuário NEUTRA (cinza/papel), nunca a cor da marca
        assertTrue(skinSpec(Skin.OPEN).traits.neutralUserBubble)
        assertTrue(skinSpec(Skin.CRAIL).traits.neutralUserBubble)
        assertTrue(skinSpec(Skin.SPARK).traits.neutralUserBubble)
        // Axion COLD: bolha azul é assinatura original
        assertFalse(skinSpec(Skin.AXION).traits.neutralUserBubble)
    }

    @Test
    fun sparkEnviarAzulChapadoComoOGemini() {
        // Gemini real: botão AZUL CHAPADO com seta ↑ — gradiente só no greeting
        val spark = skinSpec(Skin.SPARK)
        assertEquals(com.suxddev.axion.theme.SendStyle.BRAND, spark.traits.sendStyle)
        assertEquals(com.suxddev.axion.theme.SendGlyph.UP, spark.traits.sendGlyph)
        // o gradiente 3-cores continua sendo a assinatura do wordmark/empty state
        assertEquals(3, spark.traits.brandGradient.size)
    }

    @Test
    fun gradientesDeSkinSempreDefinidos() {
        Skin.entries.forEach { skin ->
            // Axion usa o mesmo par azul→violeta do site; Open é vazio (chapado)
            val grad = SkinBrandGradient.getValue(skin)
            when (skin) {
                Skin.OPEN -> assertTrue(grad.isEmpty())
                Skin.AXION -> assertEquals(2, grad.size)
                else -> assertTrue(grad.isNotEmpty())
            }
            // o spec sempre carrega o MESMO gradiente do mapa (uma fonte da verdade)
            assertEquals(grad, skinSpec(skin).traits.brandGradient)
        }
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
