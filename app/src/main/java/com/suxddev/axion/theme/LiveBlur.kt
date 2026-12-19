package com.suxddev.axion.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

/**
 * BLUR DE PROFUNDIDADE (v2.2) — o "Live Blur" OneUI de verdade.
 *
 * Contrato (definido pelo usuário; a OneUI confirma — docs Samsung "Visual
 * depth"): blur é HIERARQUIA, não decoração. O conteúdo só desfoca quando
 * algo está POR CIMA (menu de conversas, sheet); chat em foco = cristalino,
 * SEMPRE. O v2.1 borrava o histórico enquanto a resposta gerava
 * (respirando/pulso/foco) — o oposto do contrato, removido.
 *
 * Mecânica: RenderEffect real na camada do CONTEÚDO (minSdk 31 = todo
 * Android 12+ com aceleração de GPU — Xclipse 550 inclusa), raio animado
 * por spring no progresso do overlay. O scrim do drawer faz o "dim".
 * Sem checagem de "hardware fraco" desligando blur em silêncio: ligado
 * é blur de verdade; quem quiser economia desliga o toggle.
 */
data class LiveBlurConfig(
    val enabled: Boolean = true,
    /** 0..1 → raio final entre 10dp e 40dp (OneUI não economiza no raio) */
    val intensity: Float = 0.65f,
) {
    companion object {
        val DEFAULT = LiveBlurConfig()
    }
}

/** Raio dp do blur de profundidade (0 = desligado; senão 10..40dp). */
fun depthBlurRadiusDp(cfg: LiveBlurConfig): Float {
    if (!cfg.enabled) return 0f
    return 10f + 30f * cfg.intensity.coerceIn(0f, 1f)
}

/**
 * O blur em si: RenderEffect proporcional ao `progress` (0..1) do overlay —
 * `animateFloatAsState` no call-site alimenta a mola. Os valores são lidos
 * DENTRO do graphicsLayer: anima em draw-phase, zero recomposition/layout.
 */
fun Modifier.depthBlur(radiusDp: Float, progress: Float): Modifier {
    if (radiusDp <= 0f || progress <= 0.015f) return this
    return graphicsLayer {
        val r = radiusDp.dp.toPx() * progress.coerceIn(0f, 1f)
        if (r > 0.5f) renderEffect = BlurEffect(r, r, TileMode.Clamp)
    }
}

/**
 * Cursor de streaming: pulso contínuo (o texto "digita" e o cursor respira).
 * [0..1] — 1 = totalmente aceso.
 */
@Composable
fun rememberStreamingCursorAlpha(): Float {
    val t = rememberInfiniteTransition(label = "cursor")
    val a by t.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(420, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "alpha",
    )
    return a
}
