package com.suxddev.axion.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.unit.dp
import com.suxddev.axion.api.ChatMsg
import com.suxddev.axion.theme.GlassSurface
import com.suxddev.axion.theme.LocalEraSpec

@Composable
fun ChatBubble(msg: ChatMsg) {
    val isUser = msg.role == "user"
    val c = MaterialTheme.colorScheme
    val era = LocalEraSpec.current

    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = era.traits.itemVerticalPadding / 2),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
    ) {
        GlassSurface(
            modifier = Modifier.fillMaxWidth(if (isUser) 0.86f else 0.94f),
            shape = MaterialTheme.shapes.large,
            tint = if (isUser) c.primaryContainer else c.surface,
        ) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                if (msg.reasoning.isNotBlank()) {
                    var showReasoning by remember { mutableStateOf(false) }
                    Text(
                        if (showReasoning) "▾ raciocínio (não faz parte da resposta)" else "▸ raciocínio",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.tertiary,
                        modifier = Modifier
                            .clickable { showReasoning = !showReasoning }
                            .padding(bottom = 6.dp),
                    )
                    if (showReasoning) {
                        Text(
                            msg.reasoning,
                            style = MaterialTheme.typography.bodySmall,
                            fontStyle = FontStyle.Italic,
                            color = c.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                    }
                }

                Text(
                    text = msg.content.ifBlank { if (!msg.done) "…" else "" },
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (isUser) c.onPrimaryContainer else c.onSurface,
                )

                if (msg.sources.isNotEmpty()) {
                    val uri = LocalUriHandler.current
                    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("fontes", style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
                        msg.sources.forEach { s ->
                            Text(
                                "· ${s.title}",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.primary,
                                modifier = Modifier.clickable { uri.openUri(s.url) },
                            )
                        }
                    }
                }

                if (msg.done && (msg.model.isNotBlank() || msg.usage != null)) {
                    Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (msg.model.isNotBlank()) {
                            Text(msg.model, style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
                        }
                        msg.usage?.let { u ->
                            Text(
                                "${u.generated} tok · ${u.ms / 1000.0}s",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}
