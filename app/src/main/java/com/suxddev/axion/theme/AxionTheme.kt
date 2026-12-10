package com.suxddev.axion.theme

import android.app.ActivityManager
import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.rememberHazeState

/** Monet: OFF = identidade fixa · SYSTEM = dynamic color do Android · AXION = /api/vision/palette. */
enum class MonetMode(val id: String) {
    OFF("off"),
    SYSTEM("system"),
    AXION("axion");

    companion object {
        fun fromId(id: String?): MonetMode = entries.firstOrNull { it.id == id } ?: OFF
    }
}

val LocalEra = compositionLocalOf { EraPreset.EXPRESSIVE_2 }
val LocalEraSpec = compositionLocalOf { eraSpec(EraPreset.EXPRESSIVE_2) }
val LocalHazeState = compositionLocalOf { HazeState() }

/** Toggle de vidro efetivo (config do usuário + limites do hardware). */
val LocalGlassEnabled = compositionLocalOf { false }

/**
 * Android não expõe um "prefers-reduced-transparency" público como a web.
 * Aproximação conservadora: aparelhos com pouca RAM caem no visual "flat"
 * (sem blur, superfície quase opaca) — o toggle do usuário sempre tem a palavra final.
 */
fun isLowRamDevice(context: Context): Boolean {
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    return am?.isLowRamDevice == true
}

/**
 * Tema raiz do Axion Companion.
 *
 * Hierarquia de cor (quando dois pais brigam):
 *  · Monet recolore, NUNCA re-forma — shapes/motion vêm SEMPRE de [era];
 *  · SYSTEM e AXION têm a mesma precedência (o usuário escolheu uma das duas);
 *  · Liquid Glass é camada visual POR CIMA de tudo, sem mudar cor nem forma.
 *
 * Dark-first: light só existe no MATERIAL_YOU (light clássico), seguindo o sistema.
 * Todo o resto é dark sempre.
 */
@Composable
fun AxionTheme(
    era: EraPreset,
    monet: MonetMode,
    glassEnabled: Boolean,
    axionCores: List<String>,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val spec = remember(era) { eraSpec(era) }
    val hazeState = rememberHazeState()

    val dark = when (era) {
        EraPreset.MATERIAL_YOU -> isSystemInDarkTheme()
        else -> true
    }

    val fixed = remember { axionFixedPalette() }
    val vision = remember(axionCores) { paletteFromCores(axionCores) }

    val scheme = when (monet) {
        MonetMode.SYSTEM -> if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        MonetMode.AXION -> {
            val p = vision ?: fixed
            if (dark) p.dark else p.light
        }
        MonetMode.OFF -> if (dark) fixed.dark else fixed.light
    }

    val glassOk = glassEnabled && !isLowRamDevice(context)

    MaterialTheme(
        colorScheme = scheme,
        shapes = spec.shapes,
        typography = spec.typography,
    ) {
        CompositionLocalProvider(
            LocalEra provides era,
            LocalEraSpec provides spec,
            LocalHazeState provides hazeState,
            LocalGlassEnabled provides glassOk,
        ) {
            content()
        }
    }
}
