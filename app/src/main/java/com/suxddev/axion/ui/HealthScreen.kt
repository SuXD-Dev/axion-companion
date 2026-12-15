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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suxddev.axion.theme.GlassSurface
import com.suxddev.axion.vm.AxionViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HealthScreen(vm: AxionViewModel, onBack: () -> Unit) {
    // voltar do sistema volta pro chat — não mata o app (targetSdk 36 / predictive back)
    BackHandler(onBack = onBack)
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
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                val h = vm.health
                if (h == null) {
                    GlassSurface(
                        Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        solid = true,
                        tint = c.errorContainer,
                    ) {
                        Column(Modifier.padding(20.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                StatusDot(c.onErrorContainer)
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    "axiond offline",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = c.onErrorContainer,
                                )
                            }
                            Text(
                                "o app abre mesmo assim. Sobe o daemon no Termux (bash COLD.sh --run) " +
                                    "ou confere IP/porta nos ajustes.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.onErrorContainer,
                                modifier = Modifier.padding(top = 10.dp),
                            )
                        }
                    }
                } else {
                    // hero de status: estado grande + modelo, depois grid de tiles
                    GlassSurface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, solid = true) {
                        Column(Modifier.padding(20.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                StatusDot(if (h.busy) c.tertiary else c.primary)
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    if (h.busy) "gerando…" else "online",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = if (h.busy) c.tertiary else c.primary,
                                )
                            }
                            Text(
                                h.model.ifBlank { "—" },
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.onSurfaceVariant,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                            Spacer(Modifier.height(16.dp))
                            val stats = listOf(
                                "versão" to h.version,
                                "motor" to h.engine,
                                "threads" to "${h.threads} · ctx ${h.ctx}",
                                "sistema" to h.os,
                                "memórias" to if (h.memories) "SQLite ok" else "indisponível",
                                "provedores" to h.providers.toString(),
                                "estado" to if (h.busy) "gerando…" else "livre",
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                stats.chunked(2).forEach { row ->
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        row.forEach { (label, value) ->
                                            StatTile(label, value, Modifier.weight(1f))
                                        }
                                        if (row.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                GlassSurface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, solid = true) {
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
                                shape = MaterialTheme.shapes.extraLarge,
                            ) { Text("▶ subir") }
                            OutlinedButton(
                                onClick = { vm.daemonToggle(false) },
                                enabled = !vm.daemonBusy,
                                shape = MaterialTheme.shapes.extraLarge,
                            ) { Text("■ parar") }
                        }
                        if (vm.daemonLog.isNotEmpty()) {
                            val logState = rememberLazyListState()
                            GlassSurface(
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 240.dp),
                                shape = MaterialTheme.shapes.medium,
                                solid = true,
                                tint = c.surfaceContainerLowest,
                            ) {
                                LazyColumn(state = logState, modifier = Modifier.padding(12.dp)) {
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
                            // log novo aparece no fim — sem isso o texto desce atrás da dobra
                            LaunchedEffect(vm.daemonLog.size) {
                                if (vm.daemonLog.isNotEmpty()) logState.scrollToItem(vm.daemonLog.size - 1)
                            }
                        }
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = { vm.refreshHealthOnce() },
                    shape = MaterialTheme.shapes.extraLarge,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("atualizar agora") }
            }
        }
    }
}

@Composable
private fun StatusDot(color: Color) {
    Box(
        Modifier
            .size(10.dp)
            .clip(CircleShape)
            .background(color),
    )
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    GlassSurface(
        modifier,
        shape = MaterialTheme.shapes.small,
        solid = true,
        tint = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                value.ifBlank { "—" },
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}
