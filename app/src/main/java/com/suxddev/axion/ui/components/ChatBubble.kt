package com.suxddev.axion.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.suxddev.axion.api.ChatMsg
import com.suxddev.axion.theme.GlassSurface
import java.util.Locale

/**
 * Bolha de chat.
 *
 * O que mudou no redesign:
 *  · superfície SÓLIDA (vidro é chrome, leitura é sólida);
 *  · largura acompanha o CONTEÚDO (nunca mais "oi" ocupando 86% da tela);
 *  · canto do "rabo" puxado (6dp) no lado de quem mandou — assimetria de bolha;
 *  · usuário = primary sólido com onPrimary, assistente = surfaceContainerHigh;
 *  · mensagens consecutivas do mesmo papel ficam agrupadas ([groupedWithPrev]).
 */
@Composable
fun ChatBubble(msg: ChatMsg, groupedWithPrev: Boolean = false) {
    val isUser = msg.role == "user"
    val c = MaterialTheme.colorScheme

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val maxBubbleWidth = maxWidth * (if (isUser) 0.84f else 0.94f)

        Column(
            Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 14.dp, top = if (groupedWithPrev) 2.dp else 12.dp),
            horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
        ) {
            val baseShape = MaterialTheme.shapes.large as? CornerBasedShape ?: RoundedCornerShape(20.dp)
            val bubbleShape = RoundedCornerShape(
                topStart = baseShape.topStart,
                topEnd = baseShape.topEnd,
                bottomEnd = if (isUser) CornerSize(6.dp) else baseShape.bottomEnd,
                bottomStart = if (isUser) baseShape.bottomStart else CornerSize(6.dp),
            )

            GlassSurface(
                modifier = Modifier.widthIn(max = maxBubbleWidth),
                shape = bubbleShape,
                solid = true,
                tint = if (isUser) c.primary else c.surfaceContainerHigh,
            ) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    if (msg.reasoning.isNotBlank()) {
                        var showReasoning by remember { mutableStateOf(false) }
                        Text(
                            if (showReasoning) "▾ raciocínio — não faz parte da resposta" else "▸ raciocínio",
                            style = MaterialTheme.typography.labelMedium,
                            color = c.tertiary,
                            modifier = Modifier
                                .clickable { showReasoning = !showReasoning }
                                .padding(bottom = 8.dp),
                        )
                        if (showReasoning) {
                            Text(
                                msg.reasoning,
                                style = MaterialTheme.typography.bodySmall,
                                fontStyle = FontStyle.Italic,
                                color = c.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 10.dp),
                            )
                        }
                    }

                    Text(
                        text = msg.content.ifBlank { if (!msg.done) "…" else "" },
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (isUser) c.onPrimary else c.onSurface,
                    )

                    if (msg.sources.isNotEmpty()) {
                        val uri = LocalUriHandler.current
                        Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("fontes", style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
                            msg.sources.forEach { s ->
                                Text(
                                    "· ${s.title}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.clickable { uri.openUri(s.url) },
                                )
                            }
                        }
                    }

                    if (msg.done && (msg.model.isNotBlank() || msg.usage != null)) {
                        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (msg.model.isNotBlank()) {
                                Text(
                                    msg.model,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.onSurfaceVariant.copy(alpha = 0.8f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            msg.usage?.let { u ->
                                Text(
                                    "${u.generated} tok · " +
                                        String.format(Locale.getDefault(), "%.1f", u.ms / 1000.0) + "s",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.onSurfaceVariant.copy(alpha = 0.8f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
