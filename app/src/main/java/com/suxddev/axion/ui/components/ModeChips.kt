package com.suxddev.axion.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import com.suxddev.axion.data.GenPrefs

/**
 * Chips de modo no composer: chat / work / lol.
 * NoThinking é um MODO SEPARADO (regra do projeto): botão próprio, com pop-up de
 * aviso ao ativar — nunca misturado com outro toggle. Ativo → think:false real.
 *
 * Chips totalmente redondos: pill de pill, leitura instantânea de "chip".
 */
@Composable
fun ModeChips(
    mode: String,
    onMode: (String) -> Unit,
    gen: GenPrefs,
    onGen: (GenPrefs) -> Unit,
) {
    var showNoThinkWarning by remember { mutableStateOf(false) }
    val c = MaterialTheme.colorScheme

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("chat" to "chat", "code" to "work", "lol" to "lol").forEach { (id, label) ->
            FilterChip(
                selected = mode == id,
                onClick = { onMode(id) },
                label = { Text(label) },
                shape = CircleShape,
            )
        }
        FilterChip(
            selected = gen.noThink,
            onClick = {
                if (gen.noThink) onGen(gen.copy(noThink = false)) else showNoThinkWarning = true
            },
            label = { Text("nothinking") },
            shape = CircleShape,
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = c.tertiaryContainer,
                selectedLabelColor = c.onTertiaryContainer,
            ),
        )
    }

    if (showNoThinkWarning) {
        AlertDialog(
            onDismissRequest = { showNoThinkWarning = false },
            title = { Text("NoThinking — modo avançado") },
            text = {
                Text(
                    "Responde SEM raciocínio (think:false de verdade, por provedor). " +
                        "Pode consumir mais tokens e aumentar a chance de erro. Ativar?",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onGen(gen.copy(noThink = true))
                    showNoThinkWarning = false
                }) { Text("ativar") }
            },
            dismissButton = {
                TextButton(onClick = { showNoThinkWarning = false }) { Text("cancelar") }
            },
        )
    }
}
