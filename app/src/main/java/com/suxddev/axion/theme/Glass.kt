package com.suxddev.axion.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.hazeBlur

/**
 * Liquid Glass hand-rolled sobre Haze (blur REAL de fundo).
 *
 * Regras do COLD EDITION, aplicadas DE VERDADE:
 *  · vidro só em CHROME funcional (composer, toast) — conteúdo que se LÊ usa [solid] = true;
 *  · NUNCA vidro sobre vidro: [LocalGlassDepth] força fallback sólido no aninhamento;
 *  · sem opacity/filter em ancestral de superfície de vidro (animações de saída usam
 *    só transform — o blur não pode sumir no meio de uma transição);
 *  · fallback automático: toggle desligado, hardware fraco, [solid] ou aninhamento →
 *    superfície quase opaca no mesmo shape, sem blur.
 */

val LocalGlassDepth = compositionLocalOf { 0 }
val LocalGlassConfig = compositionLocalOf { com.suxddev.axion.data.GlassConfig() }

@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape? = null,
    tint: Color? = null,
    blurRadius: Dp = 24.dp,
    solid: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val actualShape = shape ?: MaterialTheme.shapes.medium
    val baseTint = tint ?: MaterialTheme.colorScheme.surface
    val depth = LocalGlassDepth.current
    val enabled = LocalGlassEnabled.current && depth == 0 && !solid

    if (enabled) {
        val haze = LocalHazeState.current
        val cfg = LocalGlassConfig.current
        val radius = if (cfg.blurDp > 0) cfg.blurDp.dp else blurRadius
        val style = remember(radius) {
            HazeBlurStyle {
                blurRadius(radius)
                noiseFactor(0.04f)
            }
        }
        Box(
            modifier = modifier
                .hazeBlur(input = HazeInput.Sources(haze), style = style)
                .clip(actualShape)
                .background(baseTint.copy(alpha = cfg.tintAlpha))
                .border(1.dp, Color.White.copy(alpha = cfg.rimAlpha), actualShape),
        ) {
            CompositionLocalProvider(LocalGlassDepth provides depth + 1) {
                content()
            }
        }
    } else {
        // sólido/flat: sem blur, fill quase opaco — onde o texto mora, o fundo é firme.
        // Borda fina é TRAÇO DA SKIN (bordered — Crail); nas outras o tom da superfície
        // separa sozinho e o contorno 1dp era só ruído visual em toda a UI.
        val bordered = LocalSkinSpec.current.traits.bordered
        Box(
            modifier = modifier
                .clip(actualShape)
                .background(baseTint.copy(alpha = 0.97f))
                .then(
                    if (bordered) {
                        Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), actualShape)
                    } else {
                        Modifier
                    },
                ),
        ) {
            CompositionLocalProvider(LocalGlassDepth provides depth + 1) {
                content()
            }
        }
    }
}
