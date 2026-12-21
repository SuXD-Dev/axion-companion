package com.suxddev.axion.ui.components

import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suxddev.axion.api.ChatMsg
import com.suxddev.axion.theme.LocalSkinSpec
import com.suxddev.axion.theme.SkinSpec
import com.suxddev.axion.theme.AssistantMark
import com.suxddev.axion.theme.JetBrainsMono
import com.suxddev.axion.theme.rememberStreamingCursorAlpha

/**
 * Mensagem de chat — como os apps reais fazem (v2.0):
 *
 *  · USUÁRIO: bolha no lado direito, largura pelo CONTEÚDO (nunca tela cheia),
 *    canto do "rabo" puxado — raio/tail vindos da skin;
 *  · ASSISTENTE: texto SOLTO na largura de leitura (sem contêiner — igual
 *    ChatGPT/Claude/Gemini), fonte da skin (serif no Crail);
 *  · raciocínio: linha recolhível acima da resposta;
 *  · fontes de busca: links clicáveis embaixo;
 *  · actions row: copiar (clipboard de verdade) + stats discretos.
 */
@Composable
fun ChatBubble(msg: ChatMsg, groupedWithPrev: Boolean = false, streaming: Boolean = false) {
    val isUser = msg.role == "user"
    val c = MaterialTheme.colorScheme
    val spec = LocalSkinSpec.current
    val clipboard = LocalClipboardManager.current
    val uri = LocalUriHandler.current

    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
    ) {
        if (isUser) {
            // ---- bolha do usuário: largura acompanha o conteúdo, nunca a tela ----
            // NEUTRA nas skins de apps reais (cinza no ChatGPT, papel no Claude,
            // container sutil no Gemini); azul primária só no Axion COLD.
            val bubbleColor = if (spec.traits.neutralUserBubble) {
                c.surfaceContainerHighest
            } else {
                c.primary
            }
            val onBubble = if (spec.traits.neutralUserBubble) c.onSurface else c.onPrimary
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val maxBubbleWidth = maxWidth * spec.traits.userMaxWidth.coerceIn(0.5f, 0.95f)
                Column(
                    Modifier
                        .widthIn(max = maxBubbleWidth)
                        .background(
                            color = bubbleColor,
                            shape = RoundedCornerShape(
                                topStart = spec.traits.userCorner,
                                topEnd = spec.traits.userCorner,
                                bottomStart = spec.traits.userCorner,
                                bottomEnd = spec.traits.userTail, // rabo apontando pro composer
                            ),
                        )
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.End,
                ) {
                    Text(
                        msg.content,
                        style = MaterialTheme.typography.bodyLarge,
                        color = onBubble,
                    )
                }
            }
        } else {
            // ---- resposta do assistente: texto solto, com a MARCA da skin acima ----
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(top = if (groupedWithPrev) 2.dp else 0.dp),
            ) {
                if (!groupedWithPrev) AssistantMarkBadge(spec)
                if (msg.resumed) {
                    Text(
                        "⤾ stream retomado — a conexão caiu e o app continuou sozinho",
                        style = TextStyle(fontSize = 11.sp),
                        color = c.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 2.dp),
                    )
                }
                // raciocínio recolhível (think) — acima da resposta, discreto
                if (msg.reasoning.isNotBlank()) {
                    var open by remember { mutableStateOf(false) }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clickable { open = !open }
                            .padding(vertical = 4.dp, horizontal = 8.dp),
                    ) {
                        Icon(
                            if (open) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = null,
                            tint = c.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            "raciocínio",
                            style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                            color = c.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.padding(start = 4.dp),
                        )
                    }
                    if (open) {
                        Text(
                            msg.reasoning,
                            style = TextStyle(fontSize = 13.sp, lineHeight = 18.sp),
                            fontStyle = FontStyle.Italic,
                            color = c.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        )
                    }
                }

                // corpo da resposta: fonte da skin (serif no Crail, mono no Zcode)
                if (msg.content.isNotBlank() || !msg.done) {
                    if (streaming && msg.content.isNotBlank()) {
                        // cada palavra nova entra com blur → nítido (RevealText)
                        RevealText(
                            text = msg.content,
                            style = MaterialTheme.typography.bodyLarge.copy(fontFamily = spec.traits.assistantFont, color = c.onSurface),
                        )
                        Text("▌", style = MaterialTheme.typography.bodyLarge, color = c.primary)
                    } else {
                        Text(
                            text = msg.content.ifBlank { "…" },
                            style = MaterialTheme.typography.bodyLarge.copy(fontFamily = spec.traits.assistantFont),
                            color = c.onSurface,
                        )
                    }
                }

                // v2.1 — comandos RUN: executados (modo work/code): painel mono
                if (msg.cmds.isNotEmpty()) {
                    Column(
                        Modifier.padding(top = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        msg.cmds.forEach { cmd ->
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(c.surfaceContainerLowest)
                                    .border(1.dp, c.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                                    .padding(10.dp),
                            ) {
                                Text(
                                    "$ ${cmd.cmd}",
                                    style = TextStyle(fontFamily = JetBrainsMono, fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                    color = if (cmd.blocked) c.error else c.primary,
                                )
                                if (cmd.blocked && cmd.why.isNotBlank()) {
                                    Text("⊘ ${cmd.why}", style = TextStyle(fontFamily = JetBrainsMono, fontSize = 11.sp), color = c.error)
                                }
                                if (cmd.out.isNotBlank()) {
                                    Text(
                                        cmd.out.trim(),
                                        style = TextStyle(fontFamily = JetBrainsMono, fontSize = 11.sp, lineHeight = 15.sp),
                                        color = c.onSurfaceVariant,
                                    )
                                }
                                if (cmd.err.isNotBlank()) {
                                    Text(
                                        cmd.err.trim(),
                                        style = TextStyle(fontFamily = JetBrainsMono, fontSize = 11.sp, lineHeight = 15.sp),
                                        color = c.error,
                                    )
                                }
                                cmd.code?.let { code ->
                                    Text(
                                        "exit $code",
                                        style = TextStyle(fontFamily = JetBrainsMono, fontSize = 10.sp),
                                        color = if (code == 0) c.primary else c.error,
                                    )
                                }
                            }
                        }
                    }
                }

                // fontes da busca web
                if (msg.sources.isNotEmpty()) {
                    Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "fontes",
                            style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium),
                            color = c.onSurfaceVariant,
                        )
                        msg.sources.forEach { src ->
                            Text(
                                "· ${src.title}",
                                style = TextStyle(fontSize = 13.sp),
                                color = c.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.clickable { uri.openUri(src.url) },
                            )
                        }
                    }
                }

                // actions row: copiar + stats — igual apps reais
                if (msg.done) {
                    Row(
                        Modifier.padding(top = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = { clipboard.setText(AnnotatedString(msg.content)) },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                Icons.Filled.ContentCopy,
                                contentDescription = "copiar",
                                tint = c.onSurfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        if (msg.model.isNotBlank()) {
                            Text(
                                msg.model,
                                style = TextStyle(fontSize = 11.sp),
                                color = c.onSurfaceVariant.copy(alpha = 0.55f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(start = 4.dp),
                            )
                        }
                        msg.usage?.let { u ->
                            Text(
                                "${u.generated} tok · " + String.format("%,.1f", u.ms / 1000f) + "s",
                                style = TextStyle(fontSize = 11.sp),
                                color = c.onSurfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.padding(start = 4.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}


/**
 * Marca visual da skin acima da resposta — o jeito rápido de saber "em qual app
 * você está" sem ler o header: ✻ (Claude) · ✦ (Gemini) · Z (Z.ai) · >_ (ZCode).
 */
@Composable
private fun AssistantMarkBadge(spec: SkinSpec) {
    if (spec.traits.assistantMark == AssistantMark.NONE) return
    val c = MaterialTheme.colorScheme
    val tint = spec.traits.brandGradient.firstOrNull() ?: c.primary
    when (spec.traits.assistantMark) {
        AssistantMark.NONE -> {}
        AssistantMark.SPARK -> Row(
            Modifier.padding(bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Filled.AutoAwesome,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(14.dp),
            )
        }
        AssistantMark.LOGO_Z -> Text(
            "Z",
            style = TextStyle(fontWeight = FontWeight.Bold, fontSize = 14.sp).copy(
                brush = androidx.compose.ui.graphics.Brush.linearGradient(spec.traits.brandGradient),
            ),
            modifier = Modifier.padding(bottom = 2.dp),
        )
        AssistantMark.TERMINAL -> Row(
            Modifier.padding(bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                ">_",
                style = TextStyle(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold, fontSize = 12.sp),
                color = tint,
            )
        }
        AssistantMark.STARBURST -> Canvas(
            Modifier
                .padding(bottom = 5.dp)
                .size(13.dp),
        ) {
            // ✻ do Claude desenhado à mão: 3 traços cruzados (asterisco orgânico)
            val stroke = 2.2.dp.toPx()
            val r = size.minDimension / 2f
            for (deg in listOf(0f, 60f, 120f)) {
                val rad = Math.toRadians(deg.toDouble())
                val x1 = (center.x - kotlin.math.cos(rad) * r).toFloat()
                val y1 = (center.y - kotlin.math.sin(rad) * r).toFloat()
                val x2 = (center.x + kotlin.math.cos(rad) * r).toFloat()
                val y2 = (center.y + kotlin.math.sin(rad) * r).toFloat()
                drawLine(
                    color = tint,
                    start = Offset(x1, y1),
                    end = Offset(x2, y2),
                    strokeWidth = stroke,
                    cap = androidx.compose.ui.graphics.StrokeCap.Round,
                )
            }
        }
    }
}
