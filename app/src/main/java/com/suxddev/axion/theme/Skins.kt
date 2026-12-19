package com.suxddev.axion.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suxddev.axion.R

/**
 * SKINS — o novo sistema visual (v2.0). Substitui as "eras".
 *
 * Cada skin é uma aparência COMPLETA: paleta escura + clara, formas, tipografia,
 * estilo de bolha, composer, botão de enviar e fundo. Tudo inspirado nos apps
 * reais de IA (ChatGPT, Claude, Gemini), com a identidade Axion como padrão.
 *
 * Monet continua recolorindo por cima (OFF = paleta da skin · SYSTEM = dynamic
 * color · AXION = 6 cores da visão). A skin NUNCA perde forma/tipografia.
 */

enum class Skin(val id: String, val label: String, val inspiradoEm: String) {
    OPEN("open", "Open", "ChatGPT"),
    CRAIL("crail", "Crail", "Claude"),
    SPARK("spark", "Spark", "Gemini"),
    AXION("axion", "Axion", "COLD EDITION original");

    companion object {
        // ids de era antigos ("expressive-2" etc.) caem no AXION: migração silenciosa
        fun fromId(id: String?): Skin = entries.firstOrNull { it.id == id } ?: AXION
    }
}

// ---- movimento ----

/** Tokens de 120–300ms, ease-out na entrada, ease-in na saída; springs onde a skin pede. */
@Immutable
data class SkinMotion(
    val enterMs: Int,
    val exitMs: Int,
    val easingEnter: Easing,
    val easingExit: Easing,
    val springDamping: Float,
    val springStiffness: Float,
    val useSprings: Boolean,
) {
    fun <T> enter(): FiniteAnimationSpec<T> =
        if (useSprings) spring(dampingRatio = springDamping, stiffness = springStiffness)
        else tween(durationMillis = enterMs, easing = easingEnter)

    fun <T> exit(): FiniteAnimationSpec<T> =
        tween(durationMillis = exitMs, easing = easingExit)
}

// ---- traços por skin ----

enum class SendStyle { MONO, BRAND, GRADIENT }
enum class SendGlyph { UP, SPARKLE, SEND }

/**
 * Traços que não são cor nem tipo: como a skin desenha seus componentes assinatura.
 */
@Immutable
data class SkinTraits(
    /** true = resposta é texto solto na largura de leitura (ChatGPT/Claude/Gemini reais) */
    val assistantPlain: Boolean,
    /** fonte da resposta do assistente (serif no Crail, como o Claude) */
    val assistantFont: FontFamily,
    /** raio da bolha do usuário + canto do "rabo" */
    val userCorner: Dp,
    val userTail: Dp,
    /** forma do composer */
    val composerShape: Shape,
    /** botão de enviar: MONO (branco/preto), BRAND (cor da marca) ou GRADIENT */
    val sendStyle: SendStyle,
    val sendGlyph: SendGlyph,
    /** gradiente assinatura (vazio = sem gradiente) */
    val brandGradient: List<Color>,
    /** vidro no chrome por padrão */
    val glassDefault: Boolean,
    /** fundo vivo com orbes (só Axion; os apps reais são chapados) */
    val orbs: Boolean,
    /** dark segue o sistema (Axion é dark-first sempre) */
    val followsSystemDark: Boolean,
    /** borda fina em superfícies sólidas (Crail) */
    val bordered: Boolean,
    /** espaçamento vertical entre mensagens */
    val itemVerticalPadding: Dp,
    /** chips de sugestão no estado vazio */
    val suggestions: Boolean,
    /** bolha do usuário NEUTRA (cinza no ChatGPT, papel no Claude, container no Gemini) —
     *  nunca a cor da marca; false = bolha na cor primária (só Axion) */
    val neutralUserBubble: Boolean,
)

@Immutable
data class SkinSpec(
    val skin: Skin,
    val dark: ColorScheme,
    val light: ColorScheme,
    val shapes: Shapes,
    val typography: Typography,
    val traits: SkinTraits,
    val motion: SkinMotion,
)

// ---- fontes do pacote (OFL), nada de CDN ----

val SpaceGrotesk = FontFamily(
    Font(R.font.space_grotesk, weight = FontWeight.Normal),
    Font(R.font.space_grotesk, weight = FontWeight.Medium),
    Font(R.font.space_grotesk, weight = FontWeight.SemiBold),
    Font(R.font.space_grotesk, weight = FontWeight.Bold),
)
val Inter = FontFamily(
    Font(R.font.inter, weight = FontWeight.Normal),
    Font(R.font.inter, weight = FontWeight.Medium),
    Font(R.font.inter, weight = FontWeight.SemiBold),
    Font(R.font.inter, weight = FontWeight.Bold),
)
val Manrope = FontFamily(
    Font(R.font.manrope, weight = FontWeight.Normal),
    Font(R.font.manrope, weight = FontWeight.Medium),
    Font(R.font.manrope, weight = FontWeight.SemiBold),
    Font(R.font.manrope, weight = FontWeight.Bold),
    Font(R.font.manrope, weight = FontWeight.ExtraBold),
)
/** Serifada — a voz tipográfica das respostas no Crail (Tiempos no Claude real) */
val PTSerif = FontFamily(
    Font(R.font.pt_serif_regular, weight = FontWeight.Normal),
    Font(R.font.pt_serif_bold, weight = FontWeight.Bold),
)

private val EASE_OUT = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
private val EASE_IN = CubicBezierEasing(0.7f, 0f, 0.84f, 0f)
private val EASE_STANDARD = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)

private fun shapes(xs: Dp, s: Dp, m: Dp, l: Dp, xl: Dp) = Shapes(
    extraSmall = RoundedCornerShape(xs),
    small = RoundedCornerShape(s),
    medium = RoundedCornerShape(m),
    large = RoundedCornerShape(l),
    extraLarge = RoundedCornerShape(xl),
)

private fun typographyOf(
    body: FontFamily,
    display: FontFamily,
    displayWeight: FontWeight,
    bodySize: Int,
): Typography {
    val base = Typography()
    fun TextStyle.with(f: FontFamily, w: FontWeight? = null, size: Int? = null): TextStyle =
        copy(fontFamily = f, fontWeight = w ?: fontWeight, fontSize = (size ?: fontSize.value.toInt()).sp)
    return base.copy(
        displayLarge = base.displayLarge.with(display, displayWeight),
        displayMedium = base.displayMedium.with(display, displayWeight),
        displaySmall = base.displaySmall.with(display, displayWeight),
        headlineLarge = base.headlineLarge.with(display, displayWeight),
        headlineMedium = base.headlineMedium.with(display, displayWeight),
        headlineSmall = base.headlineSmall.with(display, displayWeight),
        titleLarge = base.titleLarge.with(display, FontWeight.SemiBold),
        titleMedium = base.titleMedium.with(body, FontWeight.SemiBold),
        titleSmall = base.titleSmall.with(body, FontWeight.Medium),
        bodyLarge = base.bodyLarge.with(body, size = bodySize),
        bodyMedium = base.bodyMedium.with(body, size = bodySize - 2),
        bodySmall = base.bodySmall.with(body),
        labelLarge = base.labelLarge.with(body, FontWeight.SemiBold),
        labelMedium = base.labelMedium.with(body, FontWeight.Medium),
        labelSmall = base.labelSmall.with(body),
    )
}

// =====================================================================
// OPEN — inspirado no ChatGPT: grafite #212121, verde 10A37F, enviar
// branco circular com seta pra cima, resposta em texto solto.
// =====================================================================

private fun openDark() = darkColorScheme(
    primary = Color(0xFF10A37F),
    onPrimary = Color(0xFF04241B),
    primaryContainer = Color(0xFF0E4A3A),
    onPrimaryContainer = Color(0xFF8FE3C4),
    secondary = Color(0xFFB4B4B4),
    onSecondary = Color(0xFF1C1C1C),
    secondaryContainer = Color(0xFF303030),
    onSecondaryContainer = Color(0xFFE0E0E0),
    tertiary = Color(0xFF8E8E93),
    onTertiary = Color(0xFF1C1C1C),
    background = Color(0xFF212121),
    onBackground = Color(0xFFECECEC),
    surface = Color(0xFF212121),
    onSurface = Color(0xFFECECEC),
    surfaceVariant = Color(0xFF2A2A2A),
    onSurfaceVariant = Color(0xFF9B9B9B),
    surfaceContainerLowest = Color(0xFF181818),
    surfaceContainerLow = Color(0xFF262626),
    surfaceContainer = Color(0xFF2A2A2A),
    surfaceContainerHigh = Color(0xFF303030),
    surfaceContainerHighest = Color(0xFF363636),
    outline = Color(0xFF3D3D3D),
    outlineVariant = Color(0xFF2E2E2E),
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF2B0808),
    errorContainer = Color(0xFF3D1A1A),
    onErrorContainer = Color(0xFFFFB3B3),
    scrim = Color.Black,
)

private fun openLight() = lightColorScheme(
    primary = Color(0xFF0D8A6A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC9F3E3),
    onPrimaryContainer = Color(0xFF04352A),
    secondary = Color(0xFF565656),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFECECEC),
    onSecondaryContainer = Color(0xFF1F1F1F),
    tertiary = Color(0xFF8E8E93),
    onTertiary = Color.White,
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF0D0D0D),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0D0D0D),
    surfaceVariant = Color(0xFFF7F7F7),
    onSurfaceVariant = Color(0xFF6E6E6E),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFAFAFA),
    surfaceContainer = Color(0xFFF7F7F7),
    surfaceContainerHigh = Color(0xFFECECEC),
    surfaceContainerHighest = Color(0xFFE3E3E3),
    outline = Color(0xFFD5D5D5),
    outlineVariant = Color(0xFFE8E8E8),
    error = Color(0xFFC53030),
    onError = Color.White,
    errorContainer = Color(0xFFFFE0E0),
    onErrorContainer = Color(0xFF5C1010),
    scrim = Color.Black,
)

// =====================================================================
// CRAIL — inspirado no Claude: marfim F0EEE6, terracota D97757,
// respostas em SERIF, enviar terracota com seta pra cima.
// =====================================================================

private fun crailDark() = darkColorScheme(
    primary = Color(0xFFD97757),
    onPrimary = Color(0xFF2B110A),
    primaryContainer = Color(0xFF4A2A1D),
    onPrimaryContainer = Color(0xFFF2A98D),
    secondary = Color(0xFFA8A49A),
    onSecondary = Color(0xFF22211F),
    secondaryContainer = Color(0xFF3B3935),
    onSecondaryContainer = Color(0xFFDAD6CB),
    tertiary = Color(0xFF8B9A7B),
    onTertiary = Color(0xFF1C2117),
    background = Color(0xFF262625),
    onBackground = Color(0xFFF5F4EE),
    surface = Color(0xFF262625),
    onSurface = Color(0xFFF5F4EE),
    surfaceVariant = Color(0xFF30302E),
    onSurfaceVariant = Color(0xFFB0ACA0),
    surfaceContainerLowest = Color(0xFF1D1D1C),
    surfaceContainerLow = Color(0xFF2A2A29),
    surfaceContainer = Color(0xFF30302E),
    surfaceContainerHigh = Color(0xFF37352F),
    surfaceContainerHighest = Color(0xFF3E3C36),
    outline = Color(0xFF4A4842),
    outlineVariant = Color(0xFF35342F),
    error = Color(0xFFFF7A66),
    onError = Color(0xFF2B0B06),
    errorContainer = Color(0xFF42201A),
    onErrorContainer = Color(0xFFFFB8A8),
    scrim = Color.Black,
)

private fun crailLight() = lightColorScheme(
    primary = Color(0xFFC45D3F),
    onPrimary = Color(0xFFFFF4EF),
    primaryContainer = Color(0xFFF6D9CB),
    onPrimaryContainer = Color(0xFF52200F),
    secondary = Color(0xFF6F6F66),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE6E2D6),
    onSecondaryContainer = Color(0xFF26251F),
    tertiary = Color(0xFF6B7A5E),
    onTertiary = Color.White,
    background = Color(0xFFF0EEE6),
    onBackground = Color(0xFF262625),
    surface = Color(0xFFFAF9F4),
    onSurface = Color(0xFF262625),
    surfaceVariant = Color(0xFFE8E4D9),
    onSurfaceVariant = Color(0xFF6F6F66),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF4F2E9),
    surfaceContainer = Color(0xFFEDEBE1),
    surfaceContainerHigh = Color(0xFFE6E2D6),
    surfaceContainerHighest = Color(0xFFDFDBCE),
    outline = Color(0xFFC9C4B6),
    outlineVariant = Color(0xFFE0DCCF),
    error = Color(0xFFB3452E),
    onError = Color.White,
    errorContainer = Color(0xFFF9DED6),
    onErrorContainer = Color(0xFF4E1508),
    scrim = Color.Black,
)

// =====================================================================
// SPARK — inspirado no Gemini: #131314 chapado, azul A8C7FA/0B57D0,
// enviar com GRADIENTE azul→roxo→rosa e glifo ✦ (AutoAwesome).
// =====================================================================

private fun sparkDark() = darkColorScheme(
    primary = Color(0xFFA8C7FA),
    onPrimary = Color(0xFF0A2E5C),
    primaryContainer = Color(0xFF1E3A5F),
    onPrimaryContainer = Color(0xFFD3E3FD),
    secondary = Color(0xFFC36BF4),
    onSecondary = Color(0xFF2A0B3F),
    secondaryContainer = Color(0xFF33214A),
    onSecondaryContainer = Color(0xFFEBD3FA),
    tertiary = Color(0xFFF45C9C),
    onTertiary = Color(0xFF40081F),
    background = Color(0xFF131314),
    onBackground = Color(0xFFE3E3E3),
    surface = Color(0xFF131314),
    onSurface = Color(0xFFE3E3E3),
    surfaceVariant = Color(0xFF1E1F20),
    onSurfaceVariant = Color(0xFF9AA0A6),
    surfaceContainerLowest = Color(0xFF0D0D0E),
    surfaceContainerLow = Color(0xFF17181A),
    surfaceContainer = Color(0xFF1E1F20),
    surfaceContainerHigh = Color(0xFF242527),
    surfaceContainerHighest = Color(0xFF2B2C2E),
    outline = Color(0xFF35363A),
    outlineVariant = Color(0xFF242527),
    error = Color(0xFFFF8A80),
    onError = Color(0xFF2B0603),
    errorContainer = Color(0xFF3D1613),
    onErrorContainer = Color(0xFFFFC5BD),
    scrim = Color.Black,
)

private fun sparkLight() = lightColorScheme(
    primary = Color(0xFF0B57D0),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD3E3FD),
    onPrimaryContainer = Color(0xFF041E49),
    secondary = Color(0xFF8430CE),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEBD3FA),
    onSecondaryContainer = Color(0xFF2A0B3F),
    tertiary = Color(0xFFB83B77),
    onTertiary = Color.White,
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF1F1F1F),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1F1F1F),
    surfaceVariant = Color(0xFFF0F4F9),
    onSurfaceVariant = Color(0xFF5F6368),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF7F9FC),
    surfaceContainer = Color(0xFFF0F4F9),
    surfaceContainerHigh = Color(0xFFE8EDF4),
    surfaceContainerHighest = Color(0xFFDDE3EC),
    outline = Color(0xFFC4C7CC),
    outlineVariant = Color(0xFFE3E6EA),
    error = Color(0xFFB3261E),
    onError = Color.White,
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    scrim = Color.Black,
)

// =====================================================================
// AXION — a identidade original COLD EDITION: azul 4da3ff + violeta
// b48fff sobre 0a0d14, orbes no fundo, vidro no chrome, bolhas dos 2 lados.
// =====================================================================

/** Gradiente assinatura de cada skin (vazio = sem gradiente). */
val SkinBrandGradient: Map<Skin, List<Color>> = mapOf(
    Skin.OPEN to emptyList(),
    Skin.CRAIL to listOf(Color(0xFFD97757), Color(0xFFB4552F)),
    Skin.SPARK to listOf(Color(0xFF4E86F7), Color(0xFFC36BF4), Color(0xFFF45C9C)),
    Skin.AXION to listOf(Color(0xFF4DA3FF), Color(0xFFB48FFF)),
)

fun skinSpec(skin: Skin): SkinSpec {
    val axion = axionFixedPalette()
    return when (skin) {
        Skin.OPEN -> SkinSpec(
            skin = skin,
            dark = openDark(),
            light = openLight(),
            shapes = shapes(4.dp, 8.dp, 12.dp, 16.dp, 24.dp),
            typography = typographyOf(Inter, Inter, FontWeight.SemiBold, 16),
            traits = SkinTraits(
                assistantPlain = true,
                assistantFont = Inter,
                userCorner = 22.dp,
                userTail = 8.dp,
                composerShape = RoundedCornerShape(28.dp),
                sendStyle = SendStyle.MONO,
                sendGlyph = SendGlyph.UP,
                brandGradient = SkinBrandGradient.getValue(skin),
                glassDefault = false,
                orbs = false,
                followsSystemDark = true,
                bordered = false,
                itemVerticalPadding = 14.dp,
                suggestions = true,
                neutralUserBubble = true,
            ),
            motion = SkinMotion(180, 140, EASE_STANDARD, EASE_IN, 1f, 400f, useSprings = false),
        )

        Skin.CRAIL -> SkinSpec(
            skin = skin,
            dark = crailDark(),
            light = crailLight(),
            shapes = shapes(6.dp, 12.dp, 16.dp, 22.dp, 28.dp),
            typography = typographyOf(Inter, PTSerif, FontWeight.Bold, 16),
            traits = SkinTraits(
                assistantPlain = true,
                assistantFont = PTSerif,
                userCorner = 20.dp,
                userTail = 6.dp,
                composerShape = RoundedCornerShape(24.dp),
                sendStyle = SendStyle.BRAND,
                sendGlyph = SendGlyph.UP,
                brandGradient = SkinBrandGradient.getValue(skin),
                glassDefault = false,
                orbs = false,
                followsSystemDark = true,
                bordered = true,
                itemVerticalPadding = 14.dp,
                suggestions = true,
                neutralUserBubble = true,
            ),
            motion = SkinMotion(200, 150, EASE_OUT, EASE_IN, 1f, 400f, useSprings = false),
        )

            Skin.SPARK -> SkinSpec(
            skin = skin,
            dark = sparkDark(),
            light = sparkLight(),
            shapes = shapes(12.dp, 16.dp, 20.dp, 28.dp, 32.dp),
            typography = typographyOf(Manrope, Manrope, FontWeight.Bold, 16),
            traits = SkinTraits(
                assistantPlain = true,
                assistantFont = Manrope,
                userCorner = 24.dp,
                userTail = 8.dp,
                composerShape = RoundedCornerShape(32.dp),
                // Gemini real: botão AZUL CHAPADO com seta (o gradiente fica só no
                // greeting/splash); o gradiente 3-cores aqui é a assinatura do wordmark
                sendStyle = SendStyle.BRAND,
                sendGlyph = SendGlyph.UP,
                brandGradient = SkinBrandGradient.getValue(skin),
                glassDefault = false,
                orbs = false,
                followsSystemDark = true,
                bordered = false,
                itemVerticalPadding = 16.dp,
                suggestions = true,
                neutralUserBubble = true,
            ),
            motion = SkinMotion(250, 180, EASE_OUT, EASE_IN, 0.8f, 320f, useSprings = true),
        )

        Skin.AXION -> SkinSpec(
            skin = skin,
            dark = axion.dark,
            light = axion.light,
            shapes = shapes(16.dp, 20.dp, 24.dp, 32.dp, 36.dp),
            typography = typographyOf(Inter, SpaceGrotesk, FontWeight.ExtraBold, 16),
            traits = SkinTraits(
                assistantPlain = false, // bolha também na resposta — visual COLD original
                assistantFont = Inter,
                userCorner = 20.dp,
                userTail = 6.dp,
                composerShape = RoundedCornerShape(32.dp),
                sendStyle = SendStyle.GRADIENT,
                sendGlyph = SendGlyph.SEND,
                brandGradient = SkinBrandGradient.getValue(skin),
                glassDefault = true,
                orbs = true,
                followsSystemDark = false, // dark-first SEMPRE
                bordered = false,
                itemVerticalPadding = 12.dp,
                suggestions = false,
                neutralUserBubble = false, // bolha azul COLD é assinatura do Axion
            ),
            motion = SkinMotion(300, 200, EASE_OUT, EASE_IN, 0.6f, 400f, useSprings = true),
        )
    }
}
