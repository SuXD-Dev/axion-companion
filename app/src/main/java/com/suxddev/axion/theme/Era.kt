package com.suxddev.axion.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suxddev.axion.R

/** As 6 eras visuais. Monet recolore; a ERA manda em forma/movimento/tipografia/densidade. */
enum class EraPreset(val id: String, val label: String, val years: String) {
    MATERIAL_2("material-2", "Material 2", "2018–2021"),
    MATERIAL_YOU("material-you", "Material You", "2021–2023"),
    MATERIAL_REFINED("material-refined", "Material Refined", "2023–2024"),
    EXPRESSIVE_1("expressive-1", "Expressive 1", "2024–2025"),
    EXPRESSIVE_2("expressive-2", "Expressive 2", "2025–2026"),
    MIUIX("miuix", "MiuiX", "MIUI / HyperOS");

    companion object {
        fun fromId(id: String?): EraPreset = entries.firstOrNull { it.id == id } ?: EXPRESSIVE_2
    }
}

/** Movimento por era: tokens de 100–300ms, ease-out na entrada, ease-in na saída; springs onde a era pede. */
@Immutable
data class EraMotion(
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

/** Traços visuais que NÃO são cor: tudo que torna cada era reconhecível. */
@Immutable
data class EraTraits(
    val fabShape: Shape,
    val elevation: Dp,
    val subtleBorders: Boolean,
    val gradientAccents: Boolean,
    val glow: Boolean,
    val shapeMorph: Boolean,
    val fabMenu: Boolean,
    val buttonGroups: Boolean,
    val dense: Boolean,
    val glassDefault: Boolean,
    val itemVerticalPadding: Dp,
)

@Immutable
data class EraSpec(
    val shapes: Shapes,
    val motion: EraMotion,
    val traits: EraTraits,
    val typography: Typography,
)

// ---- Fontes do pacote (OFL), nada de CDN ----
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

private val EASE_OUT = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)   // token --ease-out do site
private val EASE_IN = CubicBezierEasing(0.7f, 0f, 0.84f, 0f)     // token --ease-in do site
private val M2_STANDARD = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)  // Material 2 standard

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

fun eraSpec(era: EraPreset): EraSpec = when (era) {
    EraPreset.MATERIAL_2 -> EraSpec(
        shapes = shapes(4.dp, 4.dp, 4.dp, 8.dp, 8.dp),
        motion = EraMotion(200, 150, M2_STANDARD, M2_STANDARD, 1f, 400f, useSprings = false),
        traits = EraTraits(
            fabShape = RoundedCornerShape(8.dp),
            elevation = 6.dp,
            subtleBorders = false,
            gradientAccents = false,
            glow = false,
            shapeMorph = false,
            fabMenu = false,
            buttonGroups = false,
            dense = false,
            glassDefault = false,
            itemVerticalPadding = 12.dp,
        ),
        typography = typographyOf(Inter, Inter, FontWeight.Bold, 16),
    )

    EraPreset.MATERIAL_YOU -> EraSpec(
        shapes = shapes(8.dp, 12.dp, 16.dp, 24.dp, 28.dp),
        motion = EraMotion(300, 200, EASE_OUT, EASE_IN, 1f, 300f, useSprings = false),
        traits = EraTraits(
            fabShape = RoundedCornerShape(16.dp),
            elevation = 1.dp,
            subtleBorders = false,
            gradientAccents = false,
            glow = false,
            shapeMorph = false,
            fabMenu = false,
            buttonGroups = false,
            dense = false,
            glassDefault = false,
            itemVerticalPadding = 16.dp,
        ),
        typography = typographyOf(Inter, SpaceGrotesk, FontWeight.SemiBold, 16),
    )

    EraPreset.MATERIAL_REFINED -> EraSpec(
        shapes = shapes(6.dp, 10.dp, 14.dp, 20.dp, 24.dp),
        motion = EraMotion(200, 150, EASE_OUT, EASE_IN, 1f, 400f, useSprings = false),
        traits = EraTraits(
            fabShape = RoundedCornerShape(16.dp),
            elevation = 0.dp,
            subtleBorders = true,
            gradientAccents = false,
            glow = false,
            shapeMorph = false,
            fabMenu = false,
            buttonGroups = false,
            dense = true,
            glassDefault = false,
            itemVerticalPadding = 10.dp,
        ),
        typography = typographyOf(Inter, SpaceGrotesk, FontWeight.SemiBold, 15),
    )

    EraPreset.EXPRESSIVE_1 -> EraSpec(
        shapes = shapes(12.dp, 16.dp, 20.dp, 28.dp, 32.dp),
        motion = EraMotion(250, 180, EASE_OUT, EASE_IN, 0.75f, 300f, useSprings = true),
        traits = EraTraits(
            fabShape = RoundedCornerShape(20.dp),
            elevation = 0.dp,
            subtleBorders = false,
            gradientAccents = false,
            glow = false,
            shapeMorph = false,
            fabMenu = false,
            buttonGroups = false,
            dense = false,
            glassDefault = false,
            itemVerticalPadding = 16.dp,
        ),
        typography = typographyOf(Inter, SpaceGrotesk, FontWeight.Bold, 16),
    )

    EraPreset.EXPRESSIVE_2 -> EraSpec(
        shapes = shapes(16.dp, 20.dp, 24.dp, 32.dp, 36.dp),
        motion = EraMotion(300, 200, EASE_OUT, EASE_IN, 0.6f, 400f, useSprings = true),
        traits = EraTraits(
            fabShape = RoundedCornerShape(24.dp),
            elevation = 0.dp,
            subtleBorders = false,
            gradientAccents = false,
            glow = false,
            shapeMorph = true,
            fabMenu = true,
            buttonGroups = true,
            dense = false,
            glassDefault = true,
            itemVerticalPadding = 18.dp,
        ),
        typography = typographyOf(Inter, SpaceGrotesk, FontWeight.ExtraBold, 16),
    )

    EraPreset.MIUIX -> EraSpec(
        shapes = shapes(12.dp, 16.dp, 22.dp, 28.dp, 32.dp),
        motion = EraMotion(250, 180, EASE_OUT, EASE_IN, 0.85f, 350f, useSprings = true),
        traits = EraTraits(
            fabShape = RoundedCornerShape(22.dp),
            elevation = 0.dp,
            subtleBorders = false,
            gradientAccents = true,
            glow = true,
            shapeMorph = false,
            fabMenu = false,
            buttonGroups = false,
            dense = false,
            glassDefault = true,
            itemVerticalPadding = 16.dp,
        ),
        typography = typographyOf(Manrope, SpaceGrotesk, FontWeight.Bold, 16),
    )
}
