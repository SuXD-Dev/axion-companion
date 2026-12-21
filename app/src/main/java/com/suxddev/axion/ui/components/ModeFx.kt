package com.suxddev.axion.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** AsciiAtom — 3 órbitas em caracteres, 3 elétrons e núcleo pulsando (Work/Code). */
@Composable
fun AsciiAtom(modifier: Modifier = Modifier, color: Color) {
    var t by remember { mutableStateOf(0f) }
    LaunchedEffect(Unit) {
        while (true) {
            t += 0.016f
            delay(16)
        }
    }
    val ring = listOf("·", ":", "+", "*")
    val core = listOf("◉", "●", "◉")
    Canvas(modifier = modifier.fillMaxSize()) {
        val cell = 12.dp.toPx()
        val cx = size.width / 2f
        val cy = size.height / 2f
        val R = minOf(size.width, size.height) * 0.34f
        val orbits = listOf(
            Triple(t * 0.9f, 0f, 1f to 0.34f),
            Triple(-t * 0.7f, 1.05f, 0.92f to 0.30f),
            Triple(t * 0.55f, 2.1f, 0.82f to 0.26f),
        )
        drawIntoCanvas { c ->
            val paint = android.graphics.Paint().apply {
                textSize = 10.dp.toPx()
                textAlign = android.graphics.Paint.Align.CENTER
                isAntiAlias = true
                typeface = android.graphics.Typeface.MONOSPACE
            }
            var y = 0f
            while (y < size.height) {
                var x = 0f
                while (x < size.width) {
                    val nx = (x - cx) / R
                    val ny = (y - cy) / R
                    var best = 9f
                    for (o in orbits) {
                        val cth = cos(o.second)
                        val sth = sin(o.second)
                        val rx = nx * cth + ny * sth
                        val ry = -nx * sth + ny * cth
                        val d = sqrt((rx / o.third.first) * (rx / o.third.first) + (ry / o.third.second) * (ry / o.third.second)) - 1f
                        if (abs(d) < best) best = abs(d)
                    }
                    val cr = sqrt(nx * nx + ny * ny)
                    if (cr < 0.12f) {
                        paint.color = color.copy(alpha = 0.9f).toArgb()
                        c.nativeCanvas.drawText(core[((t * 2).toInt() % 3 + 3) % 3], x, y, paint)
                    } else if (best < 0.085f) {
                        val a = (0.16f + (0.085f - best) * 3.2f).coerceIn(0.16f, 0.9f)
                        paint.color = color.copy(alpha = a).toArgb()
                        val idx = (best * 40f).toInt().coerceIn(0, 3)
                        c.nativeCanvas.drawText(ring[idx], x, y, paint)
                    }
                    x += cell
                }
                y += cell
            }
            for (o in orbits) {
                val a = o.first
                val ex = cos(a) * o.third.first * R
                val ey = sin(a) * o.third.second * R
                val cth = cos(o.second)
                val sth = sin(o.second)
                paint.color = color.copy(alpha = 0.95f).toArgb()
                c.nativeCanvas.drawText("✦", cx + ex * cth - ey * sth, cy + ex * sth + ey * cth, paint)
            }
        }
    }
}

/** LolFx — emojis de risada subindo do rodapé (LOL). */
@Composable
fun LolFx(modifier: Modifier = Modifier) {
    var tick by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(700)
            tick++
        }
    }
    val emojis = listOf("😂", "🤣", "😆", "😹", "😄")
    Box(modifier = modifier.fillMaxSize()) {
        repeat(6) { i ->
            Text(
                emojis[(tick + i) % emojis.size],
                fontSize = (16 + (i % 3) * 6).sp,
                color = Color.White.copy(alpha = 0.22f),
                modifier = Modifier
                    .align(if (i % 2 == 0) Alignment.BottomStart else Alignment.BottomEnd)
                    .fillMaxSize(),
            )
        }
    }
}
