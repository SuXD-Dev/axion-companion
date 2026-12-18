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

/** Monet: OFF = paleta da skin · SYSTEM = dynamic color · AXION = /api/vision/palette. */
enum class MonetMode(val id: String) {
    OFF("off"),
    SYSTEM("system"),
    AXION("axion");

    companion object {
        fun fromId(id: String?): MonetMode = entries.firstOrNull { it.id == id } ?: OFF
    }
}

val LocalSkin = compositionLocalOf { Skin.AXION }
val LocalSkinSpec = compositionLocalOf { skinSpec(Skin.AXION) }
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
 * Tema raiz do Axion Companion v2 — sistema de SKINS.
 *
 * Hierarquia (quando dois pais brigam):
 *  · Monet recolore, NUNCA re-forma — shapes/tipografia/traits vêm SEMPRE da skin;
 *  · Liquid Glass é camada POR CIMA, não muda cor nem forma;
 *  · AXION é dark-first sempre; OPEN/CRAIL/SPARK seguem o dark do sistema.
 */
@Composable
fun AxionTheme(
    skin: Skin,
    monet: MonetMode,
    glassEnabled: Boolean,
    axionCores: List<String>,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val spec = remember(skin) { skinSpec(skin) }
    val hazeState = rememberHazeState()

    val dark = if (spec.traits.followsSystemDark) isSystemInDarkTheme() else true

    val scheme = when (monet) {
        MonetMode.SYSTEM -> if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        MonetMode.AXION -> {
            val p = paletteFromCores(axionCores) ?: axionFixedPalette()
            if (dark) p.dark else p.light
        }
        MonetMode.OFF -> if (dark) spec.dark else spec.light
    }

    val glassOk = glassEnabled && !isLowRamDevice(context)

    MaterialTheme(
        colorScheme = scheme,
        shapes = spec.shapes,
        typography = spec.typography,
    ) {
        CompositionLocalProvider(
            LocalSkin provides skin,
            LocalSkinSpec provides spec,
            LocalHazeState provides hazeState,
            LocalGlassEnabled provides glassOk,
        ) {
            content()
        }
    }
}
