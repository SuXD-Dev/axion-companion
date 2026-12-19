package com.suxddev.axion.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.suxddev.axion.data.ToolEntry
import com.suxddev.axion.data.ToolsState
import com.suxddev.axion.vm.AxionViewModel

/**
 * TOOLS (v2.1) — MCPs, Skills e Plugins do app num só lugar:
 *  · MCPs    — servidores de ferramenta (arquivos, busca, memórias do axiond);
 *  · Skills  — capacidades que o assistente pode assumir (web-dev, pptx, xlsx…);
 *  · Plugins — extensões de produto (AxionCode CLI, terminal PTY).
 *
 * As ATIVAS entram no prompt de cada turno ([FERRAMENTAS CONECTADAS]) e o
 * protocolo RUN: do modo code executa de verdade no aparelho. Custom: "+ adicionar".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolsScreen(vm: AxionViewModel, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val c = MaterialTheme.colorScheme
    val tools = vm.settings.tools
    var dialogSection by remember { mutableStateOf<String?>(null) }
    var newName by remember { mutableStateOf("") }
    var newDesc by remember { mutableStateOf("") }

    fun toggle(section: String, id: String) {
        fun update(list: List<ToolEntry>) = list.map { if (it.id == id) it.copy(enabled = !it.enabled) else it }
        vm.setTools(
            when (section) {
                "mcps" -> tools.copy(mcps = update(tools.mcps))
                "skills" -> tools.copy(skills = update(tools.skills))
                else -> tools.copy(plugins = update(tools.plugins))
            },
        )
    }

    fun addCustom(section: String) {
        val name = newName.trim()
        if (name.isBlank()) return
        val entry = ToolEntry(id = "custom-${System.currentTimeMillis()}", name = name, desc = newDesc.trim(), enabled = true, builtin = false)
        vm.setTools(
            when (section) {
                "mcps" -> tools.copy(mcps = tools.mcps + entry)
                "skills" -> tools.copy(skills = tools.skills + entry)
                else -> tools.copy(plugins = tools.plugins + entry)
            },
        )
        newName = ""
        newDesc = ""
        dialogSection = null
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("ferramentas") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "voltar")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    "${tools.active().size} ferramenta(s) ativa(s) — as ativas entram no prompt de cada turno; " +
                        "o protocolo RUN: (modo code) executa de verdade no aparelho",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.onSurfaceVariant,
                )
            }
            item {
                ToolsSection(
                    title = "MCPs — Model Context Protocol",
                    subtitle = "servidores de ferramenta que o axiond já entende",
                    entries = tools.mcps,
                    onToggle = { toggle("mcps", it) },
                    onAdd = { dialogSection = "mcps" },
                )
            }
            item {
                ToolsSection(
                    title = "Skills",
                    subtitle = "capacidades que o assistente assume ao serem ativadas",
                    entries = tools.skills,
                    onToggle = { toggle("skills", it) },
                    onAdd = { dialogSection = "skills" },
                )
            }
            item {
                ToolsSection(
                    title = "Plugins",
                    subtitle = "extensões de produto plugadas no app",
                    entries = tools.plugins,
                    onToggle = { toggle("plugins", it) },
                    onAdd = { dialogSection = "plugins" },
                )
            }
        }

        if (dialogSection != null) {
            AlertDialog(
                onDismissRequest = { dialogSection = null },
                title = { Text("adicionar em ${dialogSection ?: ""}") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = newName,
                            onValueChange = { newName = it.take(24) },
                            label = { Text("nome") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = newDesc,
                            onValueChange = { newDesc = it.take(120) },
                            label = { Text("o que faz") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = { addCustom(dialogSection ?: "mcps") }) { Text("adicionar") }
                },
                dismissButton = {
                    TextButton(onClick = { dialogSection = null }) { Text("cancelar") }
                },
            )
        }
    }
}

@Composable
private fun ToolsSection(
    title: String,
    subtitle: String,
    entries: List<ToolEntry>,
    onToggle: (String) -> Unit,
    onAdd: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            }
            IconButton(onClick = onAdd) {
                Icon(Icons.Filled.Add, contentDescription = "adicionar", tint = c.primary)
            }
        }
        Spacer(Modifier.height(6.dp))
        entries.forEach { e ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(8.dp)
                        .background(
                            if (e.enabled) c.primary else c.outlineVariant,
                            androidx.compose.foundation.shape.CircleShape,
                        ),
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(e.name, style = MaterialTheme.typography.titleSmall)
                    if (e.desc.isNotBlank()) {
                        Text(e.desc, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                    }
                }
                Switch(checked = e.enabled, onCheckedChange = { onToggle(e.id) })
            }
        }
    }
}
