package com.suxddev.axion.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/**
 * Paletas do Axion — mesma matemática do site (axion-site/lib/theme/customPalettes.ts).
 *
 * Monet tem 3 estados (MonetMode): OFF usa a identidade fixa COLD EDITION, SYSTEM usa o
 * dynamic color do Android 12+, AXION usa as 6 cores vindas de /api/vision/palette.
 *
 * As 6 cores chegam na ordem: [fundo, fundo2, destaque1, destaque2, texto claro, texto suave].
 * As demais posições derivam por mistura, exatamente como paletteFromAI() do site.
 */

/** Identidade fixa COLD EDITION (dark-first). Também é o fallback quando a paleta AXION falha. */
val AXION_CORES_FIXAS = listOf("#0a0d14", "#060810", "#4da3ff", "#b48fff", "#eaf1ff", "#8fa3cf")

private val SUCCESS = Color(0xFF66DA85)
private val WARNING = Color(0xFFFFC25B)
private val DANGER = Color(0xFFFF7777)
private val INFO = Color(0xFF69CAFF)

/**
 * Parser puro (sem android.graphics): valida 6 dígitos hex e empacota ARGB.
 * null = hex inválido — NUNCA lança (a paleta vem do servidor, é dado externo).
 * Puro também = testável na JVM sem o Android SDK.
 */
fun parseHex(hex: String): Color? {
    val h = hex.trim().removePrefix("#")
    if (h.length != 6) return null
    val v = h.toIntOrNull(16) ?: return null
    return Color(0xFF000000L or v.toLong())
}

fun Color.darken(t: Float): Color = lerp(this, Color.Black, t)
fun Color.lighten(t: Float): Color = lerp(this, Color.White, t)
fun Color.mix(other: Color, t: Float): Color = lerp(this, other, t)

/** Semânticas fixas em qualquer paleta (iguais ao SEMANTIC do site). */
val SemanticSuccess get() = SUCCESS
val SemanticWarning get() = WARNING
val SemanticDanger get() = DANGER
val SemanticInfo get() = INFO

private fun darkScheme(
    bg: Color, bg2: Color, p1: Color, p2: Color, text: Color, text2: Color,
): ColorScheme {
    val surface = bg.mix(bg2, 0.35f)
    return darkColorScheme(
        primary = p1,
        onPrimary = p1.darken(0.72f),
        primaryContainer = p1.darken(0.62f),
        onPrimaryContainer = p1.lighten(0.35f),
        secondary = p2,
        onSecondary = p2.darken(0.72f),
        secondaryContainer = p2.darken(0.60f),
        onSecondaryContainer = p2.lighten(0.35f),
        tertiary = p2.lighten(0.12f),
        onTertiary = p2.darken(0.72f),
        background = bg,
        onBackground = text,
        surface = surface,
        onSurface = text,
        surfaceVariant = bg.mix(bg2, 0.5f).lighten(0.05f),
        onSurfaceVariant = text2,
        surfaceContainerLowest = bg2.darken(0.35f),
        surfaceContainerLow = bg2,
        surfaceContainer = surface,
        surfaceContainerHigh = surface.lighten(0.04f),
        surfaceContainerHighest = surface.lighten(0.08f),
        outline = bg.lighten(0.16f),
        outlineVariant = bg.lighten(0.08f),
        error = DANGER,
        onError = DANGER.darken(0.72f),
        errorContainer = DANGER.darken(0.60f),
        onErrorContainer = DANGER.lighten(0.35f),
        scrim = Color.Black,
    )
}

private fun lightScheme(
    bg: Color, p1: Color, p2: Color,
): ColorScheme {
    val lt = bg.darken(0.85f)
    val white = Color.White
    return lightColorScheme(
        primary = p1.darken(0.22f),
        onPrimary = white,
        primaryContainer = p1.lighten(0.55f),
        onPrimaryContainer = p1.darken(0.60f),
        secondary = p2.darken(0.24f),
        onSecondary = white,
        secondaryContainer = p2.lighten(0.55f),
        onSecondaryContainer = p2.darken(0.60f),
        tertiary = p2.darken(0.10f),
        onTertiary = white,
        background = white.mix(lt, 0.05f),
        onBackground = lt,
        surface = white.mix(lt, 0.02f),
        onSurface = lt,
        surfaceVariant = white.mix(lt, 0.08f),
        onSurfaceVariant = lt.mix(Color(0xFF555E6B), 0.45f),
        outline = white.mix(lt, 0.19f).darken(0.25f),
        outlineVariant = white.mix(lt, 0.11f),
        error = DANGER.darken(0.15f),
        onError = white,
    )
}

/** Paleta completa (escuro + claro) a partir das 6 cores. Reproduz paletteFromAI do site. */
data class AxionPalette(val dark: ColorScheme, val light: ColorScheme)

fun paletteFromCores(cores: List<String>): AxionPalette? {
    val parsed = cores.map { parseHex(it) }
    if (parsed.count { it != null } < 4) return null
    fun g(i: Int, fb: Color): Color = parsed.getOrNull(i) ?: fb
    val bg = g(0, Color(0xFF0A0D14))
    val bg2 = g(1, bg.darken(0.4f))
    val p1 = g(2, Color(0xFF4DA3FF))
    val p2 = g(3, Color(0xFFB48FFF))
    val text = g(4, Color(0xFFEAF1FF))
    val text2 = g(5, Color(0xFF8FA3CF))
    return AxionPalette(
        dark = darkScheme(bg, bg2, p1, p2, text, text2),
        light = lightScheme(bg, p1, p2),
    )
}

/** Identidade COLD EDITION: a mesma construção da paleta por visão, com as cores fixas. */
fun axionFixedPalette(): AxionPalette =
    paletteFromCores(AXION_CORES_FIXAS) ?: error("paleta fixa inválida")
