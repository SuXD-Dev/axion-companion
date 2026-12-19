package com.suxddev.axion.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.suxddev.axion.R
import com.suxddev.axion.theme.GlassSurface
import com.suxddev.axion.theme.LocalSkinSpec
import com.suxddev.axion.theme.LocalHazeState
import com.suxddev.axion.vm.AxionViewModel
import com.suxddev.axion.vm.Auth
import dev.chrisbanes.haze.hazeSource

enum class Screen { CHAT, CODE, TERMINAL, TOOLS, HEALTH, SETTINGS }

/**
 * Fundo: skin Axion = "shader vivo" (gradiente + orbes — é o que o Liquid Glass
 * borra de verdade). Skins inspiradas em apps reais = fundo chapado, como eles.
 */
@Composable
fun WallpaperBackground(modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val spec = LocalSkinSpec.current

    if (!spec.traits.orbs) {
        // Open/Crail/Spark/Kimi/Qwen/Zai/Zcode: fundo chapado da skin (igual apps reais)
        Box(modifier.background(c.background))
        return
    }

    Box(
        modifier = modifier.background(
            Brush.linearGradient(
                colors = listOf(c.background, c.surfaceContainerLowest, c.background),
                start = Offset.Zero,
                end = Offset(900f, 1600f),
            ),
        ),
    ) {
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .size(300.dp)
                .background(Brush.radialGradient(listOf(c.primary.copy(alpha = 0.26f), c.primary.copy(alpha = 0f))), CircleShape),
        )
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .size(340.dp)
                .background(Brush.radialGradient(listOf(c.secondary.copy(alpha = 0.18f), c.secondary.copy(alpha = 0f))), CircleShape),
        )
        Box(
            Modifier
                .align(Alignment.TopStart)
                .padding(top = 200.dp)
                .size(200.dp)
                .background(Brush.radialGradient(listOf(c.tertiary.copy(alpha = 0.12f), c.tertiary.copy(alpha = 0f))), CircleShape),
        )
    }
}

@Composable
fun AppRoot(vm: AxionViewModel) {
    var screen by remember { mutableStateOf(Screen.CHAT) }
    val haze = LocalHazeState.current

    // logout volta sempre pro chat — sem isso o re-login caía na última tela aberta
    LaunchedEffect(vm.auth) {
        if (vm.auth != Auth.OK) screen = Screen.CHAT
    }

    Box(Modifier.fillMaxSize()) {
        // a fonte do blur fica ATRÁS de tudo (vidro nunca é ancestral de vidro)
        WallpaperBackground(Modifier.fillMaxSize().hazeSource(haze))

        when (vm.auth) {
            Auth.CHECKING -> Splash()
            Auth.OPEN -> LoginScreen(vm)
            Auth.OK -> {
                // v2.1 — EXPENSIVE AS F*CK: transição de tela DIRECIONAL com spring
                // hero (overshoot), slide + fade + scale, tudo M3 Expressive.
                AnimatedContent(
                    targetState = screen,
                    transitionSpec = {
                        val forward = targetState.ordinal >= initialState.ordinal
                        val dir = if (forward) 1 else -1
                        (slideInHorizontally(
                            initialOffsetX = { it / 3 * dir },
                            animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
                        ) + fadeIn(spring(stiffness = Spring.StiffnessMedium)) +
                            scaleIn(initialScale = 0.94f, animationSpec = spring(dampingRatio = 0.7f, stiffness = 340f)))
                            .togetherWith(
                                slideOutHorizontally(
                                    targetOffsetX = { -it / 4 * dir },
                                    animationSpec = spring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium),
                                ) + fadeOut(spring(stiffness = Spring.StiffnessHigh)),
                            )
                    },
                    label = "screen",
                ) { s ->
                    when (s) {
                        Screen.CHAT -> ChatScreen(vm, onNavigate = { screen = it })
                        Screen.CODE -> CodeModeScreen(vm, onBack = { screen = Screen.CHAT })
                        Screen.TERMINAL -> TerminalScreen(vm, onBack = { screen = Screen.CHAT })
                        Screen.TOOLS -> ToolsScreen(vm, onBack = { screen = Screen.CHAT })
                        Screen.HEALTH -> HealthScreen(vm, onBack = { screen = Screen.CHAT })
                        Screen.SETTINGS -> SettingsScreen(vm, onBack = { screen = Screen.CHAT })
                    }
                }
            }
        }

        // toast global (vidro quando a skin pede; senão chapado) — some sozinho após 3.4s
        AnimatedVisibility(
            visible = vm.toast != null,
            enter = fadeIn(LocalSkinSpec.current.motion.enter()),
            exit = fadeOut(LocalSkinSpec.current.motion.exit()),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .imePadding() // sobe com o teclado aberto, nunca fica atrás do IME
                .zIndex(10f),
        ) {
            GlassSurface(
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 110.dp)
                    .fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
            ) {
                Text(
                    text = vm.toast ?: "",
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
fun Splash() {
    val c = MaterialTheme.colorScheme
    val spec = LocalSkinSpec.current
    Column(
        Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        // wordmark com o gradiente assinatura da skin (Axion: azul→violeta)
        val brand = spec.traits.brandGradient
        Text(
            "AxionApp",
            style = if (brand.isNotEmpty()) {
                MaterialTheme.typography.displayMedium.copy(brush = Brush.linearGradient(brand))
            } else {
                MaterialTheme.typography.displayMedium
            },
            color = if (brand.isEmpty()) c.onSurface else Color.Unspecified,
        )
        Text(
            "COLD EDITION",
            style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 4.sp),
            color = c.onSurfaceVariant,
            modifier = Modifier.padding(top = 10.dp),
        )
        Text(
            stringResource(R.string.signature),
            style = MaterialTheme.typography.bodySmall,
            color = c.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.padding(top = 36.dp),
        )
    }
}
