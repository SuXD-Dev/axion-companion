package com.suxddev.axion.theme

import android.graphics.RenderEffect
import android.graphics.Shader
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * LIVE BLUR (v2.1) — o blur VIVO estilo OneUI, aplicado SEM PARAR enquanto o
 * texto gera (minSdk 31 = RenderEffect de fábrica em TODO aparelho suportado).
 *
 * Como na OneUI (blur gaussiano em tempo real nos painéis flutuantes):
 *  · BREATHING — o raio respira em senoide contínua (o "live" de verdade);
 *  · PULSE     — batida com pico: sobe rápido, esvazia devagar;
 *  · FOCUS     — o histórico atrás DESFOCA fixo e a resposta nova fica NÍTIDA
 *                (spotlight na resposta — o "progressive blur" dos apps premium);
 *  · OFF       — nada (economia).
 *
 * Configurável em Ajustes: estilo, intensidade (raio máx) e velocidade.
 */

enum class LiveBlurStyle(val id: String, val label: String) {
    OFF("off", "off"),
    BREATHING("breathing", "respirando"),
    PULSE("pulse", "pulso"),
    FOCUS("focus", "foco");

    companion object {
        fun fromId(id: String?): LiveBlurStyle = entries.firstOrNull { it.id == id } ?: BREATHING
    }
}

@androidx.compose.runtime.Immutable
data class LiveBlurConfig(
    val enabled: Boolean = true,
    val style: LiveBlurStyle = LiveBlurStyle.BREATHING,
    /** 0..1 → raio máx entre 0 e 36dp */
    val intensity: Float = 0.5f,
    /** 0.25..2 → velocidade da respiração/pulso */
    val speed: Float = 1f,
) {
    companion object {
        val DEFAULT = LiveBlurConfig()
    }
}

/**
 * Fase viva 0..1 que NUNCA PARA (o "sem parar" que o usuário pediu).
 * Ler o valor dentro do graphicsLayer só redesenha a CAMADA — zero re-layout.
 */
@Composable
fun rememberLiveBlurPhase(speed: Float): Float {
    val t = rememberInfiniteTransition(label = "liveBlur")
    val period = (1500f / speed.coerceIn(0.25f, 2f)).toInt().coerceAtLeast(350)
    val phase by t.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(period, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "phase",
    )
    return phase
}

/** Raio vivo em dp para o estilo/intensidade escolhidos (0 quando inativo). */
fun liveBlurRadiusDp(cfg: LiveBlurConfig, streaming: Boolean, phase: Float): Float {
    if (!cfg.enabled || cfg.style == LiveBlurStyle.OFF || !streaming) return 0f
    val max = 36f * cfg.intensity.coerceIn(0f, 1f)
    return when (cfg.style) {
        LiveBlurStyle.BREATHING -> max * (0.42f + 0.58f * (0.5f - 0.5f * cos(2.0 * Math.PI * phase)).toFloat())
        LiveBlurStyle.PULSE -> max * abs(sin(Math.PI * phase)).toFloat()
        LiveBlurStyle.FOCUS -> max * 0.8f                 // fixo: o conteúdo atrás fica desfocado
        LiveBlurStyle.OFF -> 0f
    }
}

/**
 * Aplica o blur REAL (RenderEffect) na camada do conteúdo enquanto `streaming`.
 * minSdk 31 → nenhuma checagem de versão: TODO aparelho roda.
 */
fun Modifier.liveBlur(cfg: LiveBlurConfig, streaming: Boolean, phase: Float, density: Density): Modifier {
    val radius = liveBlurRadiusDp(cfg, streaming, phase)
    if (radius <= 0.01f) return this
    val radiusPx = with(density) { radius.dp.toPx() }
    return this.graphicsLayer {
        renderEffect = RenderEffect
            .createBlurEffect(radiusPx, radiusPx, null as Shader?, Shader.TileMode.CLAMP)
            .asComposeRenderEffect()
    }
}

/**
 * Contêiner de conveniência: segura a fase viva e aplica o blur no conteúdo
 * (uso típico: o histórico ATRÁS da resposta que está gerando, estilo FOCUS).
 */
@Composable
fun LiveBlurContainer(
    streaming: Boolean,
    cfg: LiveBlurConfig,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val phase = rememberLiveBlurPhase(cfg.speed)
    androidx.compose.foundation.layout.Box(
        modifier.then(
            Modifier.liveBlur(
                cfg,
                streaming && cfg.style != LiveBlurStyle.OFF,
                phase,
                androidx.compose.ui.platform.LocalDensity.current,
            ),
        ),
    ) { content() }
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
