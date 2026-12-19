package com.suxddev.axion.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * DESIGN DO MODO CODE (v2.1) — as 5 caras do coding agent, uma por canvas:
 *
 *  · Codex         — o app/CLI da OpenAI: quase-preto #0D0D0D, off-white #E6E6E6,
 *                    verde de sucesso, sem enfeite, mono honesto;
 *  · Claude Code   — o terminal da Anthropic: terracota #D97757 sobre #1A1918,
 *                    marca ✻, caixas com borda (é a cara da CLI, não do site);
 *  · Claude Desktop— a aba Code do app Claude Desktop: IVÓRIO claro #FAF9F5,
 *                    painéis papel com borda #D1CFC5, terracota — o modo CLARO;
 *  · Qwen Code     — CLI fork do Gemini CLI: painéis box-drawing, violeta #615CED,
 *                    gradiente roxo no header;
 *  · Qwen Coder    — o vibe do Coder/Qwen3-Coder: painéis arredondados grandes,
 *                    violeta mais doce, webapp de código no bolso.
 *
 * Fonte de tudo: JetBrains Mono (a única fonte que um coding agent merece).
 */
enum class CodeDesign(
    val id: String,
    val label: String,
    val inspiradoEm: String,
) {
    CODEX("codex", "Codex", "OpenAI Codex"),
    CLAUDE_CODE("claude-code", "Claude Code", "Anthropic CLI"),
    CLAUDE_DESKTOP("claude-desktop", "Claude Desktop", "Claude Desktop · Code"),
    QWEN_CODE("qwen-code", "Qwen Code", "Qwen Code CLI"),
    QWEN_CODER("qwen-coder", "Qwen Coder", "Qwen3-Coder");

    companion object {
        fun fromId(id: String?): CodeDesign = entries.firstOrNull { it.id == id } ?: CODEX
    }
}

@Immutable
data class CodeDesignSpec(
    val design: CodeDesign,
    /** fundo da tela */
    val bg: Color,
    /** painel/bloco de código */
    val panel: Color,
    /** texto principal */
    val fg: Color,
    /** texto secundário */
    val muted: Color,
    /** acento da marca (user, prompt, botões) */
    val accent: Color,
    /** acento 2 (gradiente do header/banner) */
    val accent2: Color,
    /** borda das caixas */
    val border: Color,
    /** ok/exit 0 */
    val ok: Color,
    /** erro/exit != 0 */
    val err: Color,
    /** título do header (o "wordmark" do canvas) */
    val header: String,
    /** glifo do prompt do input */
    val prompt: String,
    /** raio dos painéis */
    val radius: Int,
    /** banner ASCII de 1 linha (homenagem às CLIs) */
    val banner: String,
    /** true = painéis com borda 1dp (vibe CLI); false = separação por tom (vibe app) */
    val boxed: Boolean,
)

fun codeDesignSpec(d: CodeDesign): CodeDesignSpec = when (d) {
    CodeDesign.CODEX -> CodeDesignSpec(
        design = d,
        bg = Color(0xFF0D0D0D),
        panel = Color(0xFF141414),
        fg = Color(0xFFE6E6E6),
        muted = Color(0xFF9B9B9B),
        accent = Color(0xFFFFFFFF),
        accent2 = Color(0xFF74D693),
        border = Color(0xFF262626),
        ok = Color(0xFF74D693),
        err = Color(0xFFFF6B6B),
        header = "codex · axion",
        prompt = "❯",
        radius = 12,
        banner = "codex — coding agent",
        boxed = false,
    )
    CodeDesign.CLAUDE_CODE -> CodeDesignSpec(
        design = d,
        bg = Color(0xFF1A1918),
        panel = Color(0xFF232220),
        fg = Color(0xFFF0EEE6),
        muted = Color(0xFFA8A49A),
        accent = Color(0xFFD97757),
        accent2 = Color(0xFFB4552F),
        border = Color(0xFF3B3935),
        ok = Color(0xFF8B9A7B),
        err = Color(0xFFFF7A66),
        header = "claude code · axion",
        prompt = "✻",
        radius = 10,
        banner = "✻ claude code — pensa, escreve, roda",
        boxed = true,
    )
    CodeDesign.CLAUDE_DESKTOP -> CodeDesignSpec(
        design = d,
        bg = Color(0xFFFAF9F5),
        panel = Color(0xFFF0EEE6),
        fg = Color(0xFF141413),
        muted = Color(0xFF6F6F66),
        accent = Color(0xFFD97757),
        accent2 = Color(0xFFB4552F),
        border = Color(0xFFD1CFC5),
        ok = Color(0xFF6B7A5E),
        err = Color(0xFFB3452E),
        header = "claude · code",
        prompt = "❯",
        radius = 14,
        banner = "claude desktop — aba code",
        boxed = true,
    )
    CodeDesign.QWEN_CODE -> CodeDesignSpec(
        design = d,
        bg = Color(0xFF0B0D12),
        panel = Color(0xFF131722),
        fg = Color(0xFFE8EAF2),
        muted = Color(0xFF8B90A0),
        accent = Color(0xFF615CED),
        accent2 = Color(0xFF8B5CF6),
        border = Color(0xFF232941),
        ok = Color(0xFF3DC789),
        err = Color(0xFFFF7A8A),
        header = "qwen-code · axion",
        prompt = "❯",
        radius = 8,
        banner = "qwen code — agent no seu git",
        boxed = true,
    )
    CodeDesign.QWEN_CODER -> CodeDesignSpec(
        design = d,
        bg = Color(0xFF11101A),
        panel = Color(0xFF1B1A28),
        fg = Color(0xFFF1F0FA),
        muted = Color(0xFFA5A3C2),
        accent = Color(0xFF7C7CF6),
        accent2 = Color(0xFFA78BFA),
        border = Color(0xFF2A2840),
        ok = Color(0xFF34D399),
        err = Color(0xFFFF8A9A),
        header = "qwen coder · qwen3-coder",
        prompt = "❯",
        radius = 20,
        banner = "qwen3-coder — full-stack no bolso",
        boxed = false,
    )
}
