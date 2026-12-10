package com.suxddev.axion.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suxddev.axion.theme.GlassSurface
import com.suxddev.axion.vm.AxionViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HealthScreen(vm: AxionViewModel, onBack: () -> Unit) {
    val c = MaterialTheme.colorScheme

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("saúde do daemon") },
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
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                val h = vm.health
                if (h == null) {
                    GlassSurface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, tint = c.errorContainer) {
                        Column(Modifier.padding(20.dp)) {
                            Text("axiond offline", style = MaterialTheme.typography.titleMedium, color = c.onErrorContainer)
                            Text(
                                "o app abre mesmo assim. Sobe o daemon no Termux (bash COLD.sh --run) " +
                                    "ou confere IP/porta nos ajustes.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.onErrorContainer,
                                modifier = Modifier.padding(top = 8.dp),
                            )
                        }
                    }
                } else {
                    GlassSurface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
                        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("axiond online ✓", style = MaterialTheme.typography.titleMedium, color = c.primary)
                            HealthRow("versão", h.version)
                            HealthRow("modelo", h.model)
                            HealthRow("motor", h.engine)
                            HealthRow("threads", "${h.threads} · ctx ${h.ctx}")
                            HealthRow("sistema", h.os)
                            HealthRow("memórias", if (h.memories) "SQLite ok" else "indisponível")
                            HealthRow("provedores", h.providers.toString())
                            HealthRow("estado", if (h.busy) "gerando…" else "livre")
                        }
                    }
                }
            }

            item {
                GlassSurface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("controle do daemon", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "via terminal real do servidor (COLD.sh --run/--stop). " +
                                "Ao parar, a conexão cai — é o esperado.",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Button(
                                onClick = { vm.daemonToggle(true) },
                                enabled = !vm.daemonBusy,
                                shape = MaterialTheme.shapes.medium,
                            ) { Text("▶ subir") }
                            OutlinedButton(
                                onClick = { vm.daemonToggle(false) },
                                enabled = !vm.daemonBusy,
                                shape = MaterialTheme.shapes.medium,
                            ) { Text("■ parar") }
                        }
                        if (vm.daemonLog.isNotEmpty()) {
                            GlassSurface(
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 240.dp),
                                shape = MaterialTheme.shapes.medium,
                                tint = c.surfaceContainerLowest,
                            ) {
                                LazyColumn(Modifier.padding(12.dp)) {
                                    items(vm.daemonLog.size) { i ->
                                        Text(
                                            vm.daemonLog[i],
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 11.sp,
                                            color = c.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = { vm.refreshHealthOnce() },
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("atualizar agora") }
            }
        }
    }
}

@Composable
private fun HealthRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}
