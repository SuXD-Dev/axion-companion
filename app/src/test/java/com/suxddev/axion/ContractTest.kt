package com.suxddev.axion

import androidx.compose.ui.graphics.toArgb
import com.suxddev.axion.api.ApiException
import com.suxddev.axion.api.AxionApi
import com.suxddev.axion.api.CmdBlock
import com.suxddev.axion.api.Health
import com.suxddev.axion.api.PaletteResult
import com.suxddev.axion.api.SessionRow
import com.suxddev.axion.api.Sess
import com.suxddev.axion.api.isHarnessMessage
import com.suxddev.axion.data.AppSettings
import com.suxddev.axion.data.GenPrefs
import com.suxddev.axion.data.Persona
import com.suxddev.axion.theme.MonetMode
import com.suxddev.axion.theme.Skin
import com.suxddev.axion.theme.LiveBlurConfig
import com.suxddev.axion.theme.depthBlurRadiusDp
import com.suxddev.axion.theme.CodeDesign
import com.suxddev.axion.data.ToolsState
import com.suxddev.axion.data.ToolsJson
import com.suxddev.axion.terminal.AnsiStreamParser
import com.suxddev.axion.theme.SkinBrandGradient
import com.suxddev.axion.theme.axionFixedPalette
import com.suxddev.axion.theme.paletteFromCores
import com.suxddev.axion.theme.parseHex
import com.suxddev.axion.theme.skinSpec
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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

    // ---- v2.1: skins novas ----

    @Test
    fun skinsNovasAssinaturaVisualCorreta() {
        // Kimi: brand book Moonshot — azul 007CFF no light, ciano 00F6FF no gradiente
        val kimi = skinSpec(Skin.KIMI)
        assertEquals(0xFF007CFF.toInt(), kimi.light.primary.toArgb())
        assertEquals(2, kimi.traits.brandGradient.size)

        // Qwen: violeta oficial 615CED no light
        val qwen = skinSpec(Skin.QWEN)
        assertEquals(0xFF615CED.toInt(), qwen.light.primary.toArgb())

        // Zai: azul de marca 1F8AFF sobre quase-preto, dark-first
        val zai = skinSpec(Skin.ZAI)
        assertEquals(0xFF1F8AFF.toInt(), zai.dark.primary.toArgb())
        assertFalse(zai.traits.followsSystemDark)

        // Zcode: mono JetBrains + marca terminal + bordas de IDE
        val zcode = skinSpec(Skin.ZCODE)
        assertEquals(com.suxddev.axion.theme.AssistantMark.TERMINAL, zcode.traits.assistantMark)
        assertTrue(zcode.traits.bordered)
    }

    @Test
    fun bolhaNeutraNasSkinsReaisV21() {
        listOf(Skin.KIMI, Skin.QWEN, Skin.ZAI, Skin.ZCODE).forEach {
            assertTrue("skin $it deveria ter bolha neutra", skinSpec(it).traits.neutralUserBubble)
        }
    }

    @Test
    fun larguraDaBolhaSaudavelEmTodaSkin() {
        Skin.entries.forEach {
            val w = skinSpec(it).traits.userMaxWidth
            assertTrue("skin $it largura fora da faixa: $w", w in 0.5f..0.95f)
        }
    }

    // ---- v2.2: blur de profundidade OneUI (só com overlay aberto) ----

    @Test
    fun depthBlurDesligadoEhRaioZero() {
        // toggle off: NUNCA aplica RenderEffect, nem com intensidade máxima
        assertEquals(0f, depthBlurRadiusDp(LiveBlurConfig(enabled = false, intensity = 1f)))
    }

    @Test
    fun depthBlurRaioNaFaixaOneUI() {
        // fundo da faixa: 10dp mesmo com intensidade 0 (não vira blur fantasma)
        assertEquals(10f, depthBlurRadiusDp(LiveBlurConfig(enabled = true, intensity = 0f)), 0.001f)
        // topo: 40dp (OneUI não economiza no raio)
        assertEquals(40f, depthBlurRadiusDp(LiveBlurConfig(enabled = true, intensity = 1f)), 0.001f)
        // clamp: intensidade acima de 1 não estoura a faixa
        assertEquals(40f, depthBlurRadiusDp(LiveBlurConfig(enabled = true, intensity = 2.5f)), 0.001f)
        // negativo também clampa no fundo da faixa
        assertEquals(10f, depthBlurRadiusDp(LiveBlurConfig(enabled = true, intensity = -3f)), 0.001f)
    }

    // ---- v2.1: Tools (MCPs/Skills/Plugins) ----

    @Test
    fun toolsJsonRoundtrip() {
        val t = ToolsState().copy(
            skills = ToolsState.DEFAULT_SKILLS.map { it.copy(enabled = true) },
        )
        val decoded = ToolsJson.decode(ToolsJson.encode(t))
        assertEquals(t.skills.size, decoded.skills.size)
        assertEquals(true, decoded.skills.first().enabled)
        // ativos = ligados de todas as seções
        assertTrue(decoded.active().any { it.id == "axion-web" })
    }

    @Test
    fun toolsJsonCorrompidoNaoExplode() {
        assertEquals(3, ToolsJson.decode("lixo{{{{").mcps.size)  // defaults
        assertEquals(0, ToolsJson.decode("{\"mcps\":[]}").mcps.size)
    }

    // ---- v2.1: Terminal (parser ANSI) ----

    @Test
    fun ansiParserEngoleEscapeCortadoNoMeio() {
        val f = AnsiStreamParser.Feeder()
        val esc = 27.toChar().toString()   // ESC em runtime — zero escape no source
        val csi = 91.toChar().toString()  // o colchete também
        // primeira metade do escape numa chunk, resto na outra — não pode travar
        val a = f.feed("ok" + esc + csi + "3")
        assertTrue(a.isEmpty())          // nenhuma linha fechou ainda
        val b = f.feed("4mAZUL" + esc + csi + "0m fim\n")
        assertEquals(1, b.size)
        val span = b[0].spans
        assertTrue(span.any { it.fg == 4 && it.text.contains("AZUL") })
        assertTrue(span.any { it.fg == null && it.text.contains("fim") })
    }

    @Test
    fun ansiParserEstiloAtravessaLinhas() {
        val f = AnsiStreamParser.Feeder()
        val esc = 27.toChar().toString()
        val csi = 91.toChar().toString()
        val lines = f.feed(esc + csi + "31mvermelho 1\nlinha 2 ainda vermelha\n")
        assertEquals(2, lines.size)
        assertEquals(1, lines[1].spans.first().fg)   // o estilo seguiu pra linha 2
    }

    @Test
    fun codeDesignsTodosPintaveis() {
        CodeDesign.entries.forEach { d ->
            val spec = com.suxddev.axion.theme.codeDesignSpec(d)
            assertTrue("bg inválido em $d", spec.bg.alpha > 0f)
            assertTrue("accent inválido em $d", spec.accent.alpha > 0f)
            assertTrue("header vazio em $d", spec.header.isNotBlank())
        }
        assertEquals(CodeDesign.CODEX, CodeDesign.fromId("nonsense"))
        assertEquals(CodeDesign.QWEN_CODER, CodeDesign.fromId("qwen-coder"))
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

    // ---- regressão v2.1.2: o construtor do AxionApi não pode explodir ----

    /**
     * O v2.1.1 crashava NA ABERTURA: AxionApi construía ConnectionPool(0, 0ns) e
     * o OkHttp 5 exige keepAliveDuration > 0 (IllegalArgumentException) → o
     * AxionViewModel morria no init → nem dava tempo de desenhar a primeira tela.
     * Este teste monta o AxionApi exatamente como o ViewModel faz: se QUALQUER
     * inicializador do construtor explodir de novo, o CI pega ANTES do APK
     * chegar no celular. (OkHttp 5.5.1 verificado empiricamente: (0,0) lança,
     * (0,1ns) passa.)
     */
    @Test
    fun apiConstruiComoOViewModelNaoExplode() {
        val api = AxionApi(
            tokenProvider = { "" },
            baseUrl = "http://127.0.0.1:1",
        )
        assertNotNull(api)
        assertNotNull(api.toString())  // sanity: objeto de pé
    }

    // ---- regressão v2.2.1: mensagens do harness NUNCA viram bolha do usuário ----

    /**
     * O bug literal do modo Work: o axiond grava a saída de terminal como mensagem
     * user começando com "[SAÍDA DO TERMINAL — rodou em …" (com —, sem ]), e o
     * filtro antigo comparava startsWith("[SAÍDA DO TERMINAL]") — NUNCA casava.
     * Resultado: o dump do terminal aparecia como bolha do usuário ("mensagem
     * como se fosse eu, MAS NÃO É"). O prefixo REAL do daemon está fixado aqui:
     * se o axiond mudar o formato, este teste grita junto com o do site.
     */
    @Test
    fun sessFiltraMensagensDoHarness() {
        val j = JSONObject()
            .put("id", "s1")
            .put("mode", "code")
            .put(
                "messages",
                JSONArray()
                    .put(JSONObject().put("role", "user").put("content", "faz um ls aí"))
                    .put(JSONObject().put("role", "assistant").put("content", "vou rodar o ls\nRUN: ls"))
                    .put(
                        JSONObject()
                            .put("role", "user")
                            .put("content", "[SAÍDA DO TERMINAL — rodou em /data/data/com.termux/files/home/Axion]\n<terminal-output>\n$ ls\ntotal 4\n</terminal-output>"),
                    )
                    .put(
                        JSONObject()
                            .put("role", "user")
                            .put("content", "[SKILL CARREGADO: web-dev]\n<skill_content name=\"Web Dev\">...</skill_content>"),
                    )
                    .put(
                        JSONObject()
                            .put("role", "user")
                            .put("content", "[RESUMO DA CONVERSA — contexto compactado automaticamente\n<summary>\n## Objetivo\n</summary>"),
                    )
                    .put(
                        JSONObject()
                            .put("role", "user")
                            .put("content", "[RESULTADO DA BUSCA WEB — 'llama.cpp']\nfonte antiga de sessão legada"),
                    )
                    .put(JSONObject().put("role", "assistant").put("content", "o ls listou 4 arquivos")),
            )
        val s = Sess.from(j)
        assertEquals(3, s.messages.size)   // usuário, assistente, assistente — harness fora
        assertEquals("faz um ls aí", s.messages[0].content)
        assertTrue(s.messages.all { !it.content.isHarnessMessage() })
    }

    /** Mensagem NORMAL do usuário parecida com prefixo de harness precisa FICAR. */
    @Test
    fun sessNaoEscondeMensagemNormalDoUsuario() {
        val j = JSONObject()
            .put("id", "s2")
            .put(
                "messages",
                JSONArray()
                    .put(JSONObject().put("role", "user").put("content", "a SAÍDA DO TERMINAL ficou estranha, né?"))
                    .put(JSONObject().put("role", "user").put("content", "[SAÍ] também não é")),
            )
        val s = Sess.from(j)
        assertEquals(2, s.messages.size)
        // prefixo REAL do daemon é harness; parecido SEM o prefixo exato não é
        assertTrue("[SAÍDA DO TERMINAL — rodou em ~".isHarnessMessage())
        assertFalse("SAÍDA DO TERMINAL sem colchete não é harness".isHarnessMessage())
        assertFalse("[SAÍDA também não é".isHarnessMessage())
    }

    /**
     * v2.2.1 do axiond: os resultados de comando agora vêm tipados ("type":"cmd")
     * — antes eram JSON sem type e o handler do app nunca disparava. Fixa o
     * contrato do evento + o parse em CmdBlock (inclui code null quando negado).
     */
    @Test
    fun cmdEventParseiaEmCmdBlock() {
        val ok = JSONObject()
            .put("type", "cmd")
            .put("cmd", "RUN: ls")
            .put("blocked", false)
            .put("code", 0)
            .put("out", "a.txt b.txt")
            .put("err", "")
        val b1 = CmdBlock.from(ok)
        assertEquals("RUN: ls", b1.cmd)
        assertEquals(0, b1.code)
        assertFalse(b1.blocked)
        assertEquals("a.txt b.txt", b1.out)

        val blocked = JSONObject()
            .put("type", "cmd")
            .put("cmd", "MCP: filesystem read_file")
            .put("blocked", true)
            .put("why", "servidor MCP indisponível (initialize sem resposta)")
            .put("code", JSONObject.NULL)
        val b2 = CmdBlock.from(blocked)
        assertTrue(b2.blocked)
        assertNull(b2.code)
        assertTrue(b2.why.contains("MCP"))
    }
}
