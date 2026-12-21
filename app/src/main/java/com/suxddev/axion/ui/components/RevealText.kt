package com.suxddev.axion.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle

/**
 * A animação "cara": cada palavra nova nasce invisível, um pouco acima e
 * borrada; depois desce, fica nítida e o blur some. No streaming, as palavras
 * já montadas não voltam a animar — só o que CHEGA anima.
 */
@Composable
fun RevealText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyLarge,
    maxWords: Int = 400,
) {
    if (text.isBlank()) return
    val words = remember(text) { text.split(Regex("(?=\\s)")).filter { it.isNotEmpty() } }
    FlowRow(modifier = modifier) {
        words.take(maxWords).forEachIndexed { i, w ->
            val p = remember(i) { Animatable(0f) }
            LaunchedEffect(i) {
                p.animateTo(1f, tween(360, delayMillis = (i % 10) * 18, easing = FastOutSlowInEasing))
            }
            Text(
                text = w,
                style = style,
                modifier = Modifier.graphicsLayer {
                    alpha = p.value
                    translationY = (1f - p.value) * -8f
                    renderEffect =
                        if (p.value < 0.999f) BlurEffect(8f * (1f - p.value), 8f * (1f - p.value), TileMode.Clamp)
                        else null
                },
            )
        }
    }
}
